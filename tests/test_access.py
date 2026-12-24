import unittest
from unittest.mock import patch

from server.access import ClientGuard


class FakeTime:
    def __init__(self):
        self.mono_value = 1000.0
        self.day_value = "2026-12-24"

    def mono(self):
        return self.mono_value

    def day(self):
        return self.day_value

    def advance(self, seconds):
        self.mono_value += seconds


def make_guard(tokens=None, **overrides):
    time_source = FakeTime()
    params = {
        "ocr_per_minute": 8,
        "ai_per_minute": 20,
        "ocr_per_day": 120,
        "ai_per_day": 400,
        "daily_total": 3000,
        "clock": time_source.mono,
        "day_provider": time_source.day,
    }
    params.update(overrides)
    return ClientGuard(tokens, **params), time_source


class ClientGuardAuthTest(unittest.TestCase):
    def test_disabled_guard_allows_anonymous(self):
        guard, _ = make_guard(None)
        self.assertFalse(guard.enabled)
        self.assertIsNone(guard.check("/ai/explain", {}, ("203.0.113.1", 4000)))

    def test_missing_or_wrong_token_rejected(self):
        guard, _ = make_guard({"secret-token"})
        rejection = guard.check("/ai/ocr", {}, ("203.0.113.1", 4000))
        self.assertEqual((rejection.status, rejection.code), (401, "unauthorized"))
        rejection = guard.check(
            "/ai/ocr", {"X-Client-Token": "wrong"}, ("203.0.113.1", 4000)
        )
        self.assertEqual((rejection.status, rejection.code), (401, "unauthorized"))

    def test_valid_token_passes_and_header_lookup_is_case_insensitive(self):
        guard, _ = make_guard({"secret-token"})
        rejection = guard.check(
            "/ai/explain", {"x-client-token": "secret-token"}, ("203.0.113.1", 4000)
        )
        self.assertIsNone(rejection)


class ClientGuardQuotaTest(unittest.TestCase):
    def test_minute_window_is_per_endpoint_class_and_sliding(self):
        guard, clock = make_guard(
            {"t"}, ocr_per_minute=1, ai_per_minute=20, ocr_per_day=100, ai_per_day=100
        )
        peer = ("203.0.113.1", 4000)
        headers = {"X-Client-Token": "t"}

        self.assertIsNone(guard.check("/ai/ocr", headers, peer))
        second = guard.check("/ai/ocr", headers, peer)
        self.assertEqual((second.status, second.code), (429, "rate_limited"))
        # explain 与 ocr 分属不同桶，不被 OCR 分钟窗口连带。
        self.assertIsNone(guard.check("/ai/explain", headers, peer))

        clock.advance(61)
        self.assertIsNone(guard.check("/ai/ocr", headers, peer))

    def test_daily_quota_resets_with_day_provider(self):
        guard, clock = make_guard(
            {"t"}, ocr_per_minute=100, ocr_per_day=2, ai_per_day=100
        )
        peer = ("203.0.113.2", 4000)
        headers = {"X-Client-Token": "t"}

        self.assertIsNone(guard.check("/ai/ocr", headers, peer))
        self.assertIsNone(guard.check("/ai/ocr", headers, peer))
        third = guard.check("/ai/ocr", headers, peer)
        self.assertEqual((third.status, third.code), (429, "quota_exceeded"))

        clock.day_value = "2026-12-25"
        self.assertIsNone(guard.check("/ai/ocr", headers, peer))

    def test_global_daily_total_caps_all_kinds(self):
        guard, _ = make_guard(
            {"t"}, ocr_per_minute=100, ai_per_minute=100,
            ocr_per_day=100, ai_per_day=100, daily_total=2,
        )
        peer = ("203.0.113.3", 4000)
        headers = {"X-Client-Token": "t"}
        self.assertIsNone(guard.check("/ai/ocr", headers, peer))
        self.assertIsNone(guard.check("/ai/explain", headers, peer))
        capped = guard.check("/ai/embedding", headers, peer)
        self.assertEqual((capped.status, capped.code), (429, "quota_exceeded"))

    def test_quota_is_per_client_ip_for_shared_token(self):
        guard, _ = make_guard(
            {"shared"}, ai_per_minute=1, ai_per_day=100, ocr_per_day=100
        )
        first = guard.check(
            "/ai/explain", {"X-Client-Token": "shared"}, ("203.0.113.10", 4000)
        )
        second_ip = guard.check(
            "/ai/explain", {"X-Client-Token": "shared"}, ("203.0.113.11", 4000)
        )
        same_ip_again = guard.check(
            "/ai/explain", {"X-Client-Token": "shared"}, ("203.0.113.10", 4000)
        )
        self.assertIsNone(first)
        self.assertIsNone(second_ip)
        self.assertEqual((same_ip_again.status, same_ip_again.code), (429, "rate_limited"))


class ClientGuardProxyTest(unittest.TestCase):
    def test_spoofed_forwarded_for_ignored_without_trusted_proxy(self):
        guard, _ = make_guard({"t"}, ai_per_minute=1, ai_per_day=100, ocr_per_day=100)
        # 直连公网对端时即使带 XFF 也不采信，两个伪造 XFF 仍按同一 peer 计数。
        first = guard.check(
            "/ai/explain",
            {"X-Client-Token": "t", "X-Forwarded-For": "198.51.100.1"},
            ("203.0.113.20", 4000),
        )
        second = guard.check(
            "/ai/explain",
            {"X-Client-Token": "t", "X-Forwarded-For": "198.51.100.2"},
            ("203.0.113.20", 4000),
        )
        self.assertIsNone(first)
        self.assertEqual((second.status, second.code), (429, "rate_limited"))

    def test_forwarded_for_used_from_trusted_docker_proxy(self):
        guard, _ = make_guard(
            {"t"}, ai_per_minute=1, ai_per_day=100, ocr_per_day=100, trust_proxy=True
        )
        proxy_peer = ("172.17.0.1", 51000)
        first = guard.check(
            "/ai/explain",
            {"X-Client-Token": "t", "X-Forwarded-For": "198.51.100.30"},
            proxy_peer,
        )
        other_device = guard.check(
            "/ai/explain",
            {"X-Client-Token": "t", "X-Forwarded-For": "198.51.100.31"},
            proxy_peer,
        )
        same_device = guard.check(
            "/ai/explain",
            {"X-Client-Token": "t", "X-Forwarded-For": "198.51.100.30"},
            proxy_peer,
        )
        self.assertIsNone(first)
        self.assertIsNone(other_device)
        self.assertEqual((same_device.status, same_device.code), (429, "rate_limited"))

    def test_invalid_forwarded_for_falls_back_to_real_ip_header(self):
        guard = ClientGuard({"t"}, trust_proxy=True)
        ip = guard.client_ip(
            {"X-Forwarded-For": "not-an-ip", "X-Real-IP": "198.51.100.40"},
            "172.17.0.1",
        )
        self.assertEqual(ip, "198.51.100.40")


class ClientGuardEnvTest(unittest.TestCase):
    def test_from_env_reads_single_token_and_limits(self):
        env = {
            "AM_CLIENT_TOKEN": "amt-hex",
            "AM_OCR_PER_MINUTE": "3",
            "AM_AI_PER_DAY": "99",
            "AM_TRUST_PROXY": "yes",
        }
        with patch.dict("os.environ", env, clear=False):
            guard = ClientGuard.from_env()
        self.assertEqual(guard.tokens, frozenset({"amt-hex"}))
        self.assertEqual(guard.ocr_per_minute, 3)
        self.assertEqual(guard.ai_per_day, 99)
        self.assertTrue(guard.trust_proxy)

    def test_from_env_ignores_invalid_numbers(self):
        with patch.dict("os.environ", {"AM_OCR_PER_MINUTE": "abc"}, clear=False):
            guard = ClientGuard.from_env()
        self.assertEqual(guard.ocr_per_minute, 8)


if __name__ == "__main__":
    unittest.main()
