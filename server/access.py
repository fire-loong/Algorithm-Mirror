"""客户端鉴权与按来源配额（轻量应用层防护）。

边界（必须在文档中如实说明）：

- 客户端令牌是独立于 MaaS Provider Key 的低权限共享令牌，由构建参数注入 APK；
  它能阻挡匿名扫描与普通滥用，并作为配额身份，但 APK 可被逆向提取，
  不能替代「每安装实例注册 + 短期凭证」之类的强鉴权。
- 计数与配额只保存在单进程内存中，容器重启即清零，也不跨副本共享；
  当前网关严格为单容器部署。
- ``model_gateway.Window`` 的进程级全局限流继续负责供应商侧 QPS / 并发保护，
  本模块只回答「调用方是谁、某来源用了多少」，两者是不同层。
"""

from collections import deque
from dataclasses import dataclass
import hashlib
import hmac
import ipaddress
import os
import threading
import time
from typing import Callable, Mapping, Optional, Tuple


# 反向代理与网关在同一台宿主机 / 自定义 Docker 网络时，直连对端属于这些网段。
_TRUSTED_PROXY_NETWORKS = tuple(
    ipaddress.ip_network(cidr)
    for cidr in (
        "127.0.0.0/8",
        "10.0.0.0/8",
        "172.16.0.0/12",
        "192.168.0.0/16",
        "::1/128",
    )
)

# 每项：(每分钟上限, 每自然日上限)。OCR 走大图与视觉模型，成本明显更高。
_DEFAULT_LIMITS = {
    "ocr": (8, 120),
    "ai": (20, 400),
}
_DEFAULT_DAILY_TOTAL = 3000
_MINUTE_WINDOW_SECONDS = 60.0
_SUBJECT_KEY_LIMIT = 4096


@dataclass(frozen=True)
class Rejection:
    """拒绝决策；``code`` 会进入响应 JSON，供客户端映射中文提示。"""

    status: int
    code: str


def _positive_int(value: Optional[str], default: int) -> int:
    try:
        parsed = int(str(value).strip())
    except (TypeError, ValueError):
        return default
    return parsed if parsed > 0 else default


def _truthy(value: Optional[str]) -> bool:
    return str(value or "").strip().lower() in {"1", "true", "yes", "on"}


class ClientGuard:
    """令牌校验 + 按「令牌主体 + 客户端 IP」的分钟 / 日配额。"""

    def __init__(
        self,
        tokens: frozenset[str] | set[str] | tuple[str, ...] | None = None,
        *,
        ocr_per_minute: int = _DEFAULT_LIMITS["ocr"][0],
        ai_per_minute: int = _DEFAULT_LIMITS["ai"][0],
        ocr_per_day: int = _DEFAULT_LIMITS["ocr"][1],
        ai_per_day: int = _DEFAULT_LIMITS["ai"][1],
        daily_total: int = _DEFAULT_DAILY_TOTAL,
        trust_proxy: bool = False,
        clock: Callable[[], float] = time.monotonic,
        day_provider: Callable[[], str] = lambda: time.strftime("%Y-%m-%d"),
    ) -> None:
        self.tokens = frozenset(tokens or ())
        self.ocr_per_minute = ocr_per_minute
        self.ai_per_minute = ai_per_minute
        self.ocr_per_day = ocr_per_day
        self.ai_per_day = ai_per_day
        self.daily_total = daily_total
        self.trust_proxy = trust_proxy
        self._clock = clock
        self._day_provider = day_provider
        self._minute: dict[Tuple[str, str], deque[float]] = {}
        self._daily: dict[str, dict[str, int]] = {}
        self._lock = threading.RLock()

    @classmethod
    def from_env(cls, env: Optional[Mapping[str, str]] = None) -> "ClientGuard":
        values = os.environ if env is None else env
        raw_tokens = values.get("AM_CLIENT_TOKENS", "") or values.get("AM_CLIENT_TOKEN", "")
        tokens = frozenset(
            token.strip() for token in str(raw_tokens).split(",") if token.strip()
        )
        return cls(
            tokens,
            ocr_per_minute=_positive_int(values.get("AM_OCR_PER_MINUTE"), _DEFAULT_LIMITS["ocr"][0]),
            ai_per_minute=_positive_int(values.get("AM_AI_PER_MINUTE"), _DEFAULT_LIMITS["ai"][0]),
            ocr_per_day=_positive_int(values.get("AM_OCR_PER_DAY"), _DEFAULT_LIMITS["ocr"][1]),
            ai_per_day=_positive_int(values.get("AM_AI_PER_DAY"), _DEFAULT_LIMITS["ai"][1]),
            daily_total=_positive_int(values.get("AM_DAILY_TOTAL"), _DEFAULT_DAILY_TOTAL),
            trust_proxy=_truthy(values.get("AM_TRUST_PROXY")),
        )

    @property
    def enabled(self) -> bool:
        return bool(self.tokens)

    def check(
        self,
        path: str,
        headers: Mapping[str, str],
        peer: Optional[Tuple[str, int]],
    ) -> Optional[Rejection]:
        """返回 None 表示放行；否则给出 401/429 决策。通过时才计数。"""
        provided = self._header(headers, "X-Client-Token")
        if self.enabled and not self._valid_token(provided):
            return Rejection(401, "unauthorized")

        peer_host = peer[0] if peer else ""
        client_ip = self.client_ip(headers, peer_host)
        kind = "ocr" if path == "/ai/ocr" else "ai"
        subject = self._subject(provided)
        minute_key = (kind, f"{subject}|{client_ip}")
        daily_key = f"{kind}:{subject}|{client_ip}"

        with self._lock:
            now = self._clock()
            marks = self._minute.get(minute_key)
            if marks is None:
                marks = deque()
                self._minute[minute_key] = marks
            while marks and now - marks[0] >= _MINUTE_WINDOW_SECONDS:
                marks.popleft()
            minute_limit = self.ocr_per_minute if kind == "ocr" else self.ai_per_minute
            if len(marks) >= minute_limit:
                return Rejection(429, "rate_limited")

            day = self._day_provider()
            # 日桶只保留当天，跨天后旧计数自然失效。
            for old_day in [key for key in self._daily if key != day]:
                del self._daily[old_day]
            bucket = self._daily.setdefault(day, {})
            daily_limit = self.ocr_per_day if kind == "ocr" else self.ai_per_day
            if bucket.get(daily_key, 0) >= daily_limit:
                return Rejection(429, "quota_exceeded")
            if bucket.get("__total__", 0) >= self.daily_total:
                return Rejection(429, "quota_exceeded")

            marks.append(now)
            bucket[daily_key] = bucket.get(daily_key, 0) + 1
            bucket["__total__"] = bucket.get("__total__", 0) + 1

            # 来源数量在比赛规模下很小；仅在异常膨胀时回收空窗口。
            if len(self._minute) > _SUBJECT_KEY_LIMIT:
                self._minute = {key: window for key, window in self._minute.items() if window}
        return None

    def client_ip(self, headers: Mapping[str, str], peer_host: str) -> str:
        """只有直连对端是可信代理时才采用 XFF / X-Real-IP，防止外部伪造来源。"""
        if self.trust_proxy and self._is_trusted_proxy(peer_host):
            forwarded = self._header(headers, "X-Forwarded-For")
            first = forwarded.split(",")[0].strip()
            if self._is_ip(first):
                return first
            real_ip = self._header(headers, "X-Real-IP").strip()
            if self._is_ip(real_ip):
                return real_ip
        return peer_host or "unknown"

    def _valid_token(self, provided: str) -> bool:
        if not provided:
            return False
        return any(hmac.compare_digest(provided, expected) for expected in self.tokens)

    def _subject(self, provided: str) -> str:
        if not self.enabled:
            return "anon"
        return "t_" + hashlib.sha256(provided.encode("utf-8")).hexdigest()[:16]

    @staticmethod
    def _header(headers: Mapping[str, str], name: str) -> str:
        # http.client 的 HTTPMessage 大小写不敏感；普通 dict（单测）按小写键兜底。
        direct = headers.get(name)
        if direct is not None:
            return str(direct)
        lowered = name.lower()
        for key, value in headers.items():
            if str(key).lower() == lowered:
                return str(value)
        return ""

    @staticmethod
    def _is_ip(value: str) -> bool:
        try:
            ipaddress.ip_address(value)
        except ValueError:
            return False
        return True

    @staticmethod
    def _is_trusted_proxy(host: str) -> bool:
        try:
            address = ipaddress.ip_address(host)
        except ValueError:
            return False
        return any(address in network for network in _TRUSTED_PROXY_NETWORKS)
