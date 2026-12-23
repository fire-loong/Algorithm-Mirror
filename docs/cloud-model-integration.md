# 云端模型接入与迁移任务书

## 当前状态与用户决定

- 用户决定：**所有机器学习模型推理统一使用云端模型**，包括语言、视觉、OCR、Embedding 和 Rerank。不要向 APK 打包或在 Android 设备本地运行模型。
- Kotlin 中的确定性算法轨迹、输入校验、答案判定、课程规则和复习排程不是模型，可以继续在本地执行，保证核心课程离线可用。
- 截至 2026-12-19，服务端网关、Android 云端 OCR / 错答讲解和设备内模型移除均已落地；V2352A / Android 16 的迁移验收通过，之后又扩充到 18 门课并复测。剩余工作是部署生产 HTTPS 网关、补客户端访问控制与 MaaS 服务商披露、建立多场景真实题面基准、检查其他机型和评估课程检索。真实学生试用仍暂缓。
- 用户明确暂缓真实学生试用。当前工作只做云端接入、工程测试和开发者设备验收，不招募学生、不填写虚构试用结果。

## 当前尚未完成与上线前阻断

- `server.health` 默认只绑定开发机 `127.0.0.1:8000`；正式 HTTPS 网关尚未部署。Android 构建默认 `CLOUD_BASE_URL=http://127.0.0.1:8000`，只有显式传入 `-PcloudBaseUrl=https://...` 才会配置正式地址。Trial 虽有 INTERNET 权限，但拒绝明文 HTTP；当前不能把默认 APK 视为已能连接云服务器。
- 项目网关目前没有客户端鉴权，只做进程内全局限流。公网反向代理上线前应加访问控制、按来源配额 / 速率限制和滥用防护；不得用 MaaS Provider Key 作为客户端令牌，也不得把静态 Provider 密钥放入 APK。
- OCR 与讲解确认弹窗说明了发送字段和用途，但尚未明确告知模型服务商为讯飞 MaaS。上线前应在授权界面说明第三方服务商及数据处理边界，并避免把“项目网关不落盘”表述成“供应商不留存”。
- 可选 `/ai/image` WebSocket 通道仍返回 401；此外 `server.health` 当前给非 OCR 路径设置 16 KiB 请求上限，而图片以 Base64 传输，正常裁剪图会在进入 WebSocket 代理前被拒绝。此入口未被当前 Android 主流程使用；如继续保留，先修复请求上限并重新联调，否则应清楚标为不可用。

## 可用资源目录（2026-12-19 核对）

资源参数来自项目根目录的本地配置文件 `model.json`（已由 `.gitignore` 排除，不进入版本库）。**本文件只记录非敏感参数**；Bearer、`appid`、`api_key`、`api_secret` 只能通过服务端环境变量或 Secret 注入，禁止写入源码、文档、APK、日志、截图和提交记录。

### MaaS 服务

| 项目 | 值 |
| --- | --- |
| 基础地址 | `https://maas-api.cn-huabei-1.xf-yun.com/v2` |
| 认证方式 | `Authorization: Bearer <MAAS_API_KEY>`，密钥形如 `ak-` 前缀的 MaaS API Key |
| 密钥来源 | 本地 `model.json` → 服务端环境变量 `MAAS_API_KEY`；客户端和 APK 不持有 |
| 对话路径 | `POST /chat/completions` |
| 嵌入路径 | `POST /embeddings` |
| 重排路径 | `POST /rerank` |
| 已核对的 MaaS 额度 / 有效期 | `model.json` 未提供；以 MaaS 控制台为准，接入后补录，不得填写推测值 |

对话模型与用途：

| 模型 ID | 能力 | 计划用途 | 已验证 |
| --- | --- | --- | --- |
| `spark-x2.6` | 文本、视觉 | 个性化讲解、错因改写、图片题面辅助理解 | 文本 HTTP 200；视觉 HTTP 200，但测试图颜色未识别，需换样例复测 |
| `spark-x2.6-4b` | 文本 | 低延迟候选，与标准型号对比 | 文本 HTTP 200 |
| `spark-x2.6-1.7b` | 文本 | 更低成本候选，与标准型号对比 | 文本 HTTP 200 |
| `xopdeepseekocr` | OCR | 印刷题面、伪代码、C++ 转写候选 | HTTP 200；中文题面联调出现多余说明与符号误读，暂不作默认 |
| `xoppaddleocrv16` | OCR | 与上一模型同条件对比 | HTTP 200；中文题面内容完整，公式带 LaTeX 转义 |
| `xophunyuanocr` | OCR | 中文题面默认模型 | HTTP 200；标题、约束、代码与复杂度完整，选为默认 |
| `xop3qwen8bembedding` | 向量 | 题面到 18 门课程的候选检索 | HTTP 200，768 维 |
| `xop3qwen8breranker` | 重排 | 对向量 / 关键词候选排序 | HTTP 200，相关文档排第一 |

接口约定：

- 对话请求使用 `messages` 数组、`stream: false`。短输出统一设置 `max_completion_tokens` 与 `thinking: {"type":"disabled"}`，避免思考内容占满预算。
- 图片输入使用 `content` 数组中的 `image_url`，值为 `data:image/jpeg;base64,...`；单次请求只放一张裁剪图。
- OCR 使用对话接口承载，提示词要求“只输出识别文字”。不同 OCR 模型必须用同一组中文题面、C++、伪代码、边界符号、指数、旋转、阴影和低清样例比较，不能凭一次英文探测定选型。
- 嵌入请求 `{"model":"xop3qwen8bembedding","input":"..."}`，返回 `data[0].embedding`。
- 重排请求 `{"model":"xop3qwen8breranker","query":"...","documents":["..."]}`，返回 `results[].relevance_score`。
- 服务端只把 MaaS 返回的文本 / 候选结构转发给客户端；算法轨迹、正确答案、判分和复习日期仍由 Kotlin 确定性代码计算。

### 星火图像理解 WebSocket

| 项目 | 值 |
| --- | --- |
| 地址 | `wss://spark-api.cn-huabei-1.xf-yun.com/v2.1/image` |
| 域参数 | `domain: imagev3` |
| 认证方式 | `appid` + `api_key` + `api_secret` 的 HMAC-SHA256 URL 签名；与 MaaS Bearer 完全不同 |
| 凭据来源 | 服务端环境变量 `SPARK_IMAGE_APPID`、`SPARK_IMAGE_API_KEY`、`SPARK_IMAGE_API_SECRET` |
| QPS 限制 | 2（资源包硬限制，网关必须排队或拒绝超限请求） |
| 剩余额度 | 1,995,945 tokens（2026-12-19 读取） |
| 有效期 | 2027-06-06 |
| 当前联调状态 | 2026-12-19 两次握手返回 HTTP 401，原因为 `signature_mismatch`；尚未打通 |

签名规则：`canonical = "host: spark-api.cn-huabei-1.xf-yun.com\ndate: <RFC1123 GMT>\nGET /v2.1/image HTTP/1.1"`，以 `api_secret` 做 HMAC-SHA256 后 Base64，再组装 `authorization`、`date`、`host` 三个查询参数。服务端时间偏差需控制在允许范围内（此前探测偏差约 1 秒）。

401 排查顺序：确认三件套属于图像理解应用而非 MaaS；确认 `api_secret` 未经过二次编码；确认签名 canonical 的换行与请求行完全一致；确认出口时间同步。修复前该通道保持“未验证”，不得写成已可用。

### 认证隔离（必须保持）

1. MaaS 使用 `Authorization: Bearer` + 单一 `MAAS_API_KEY`，只访问 `maas-api.cn-huabei-1.xf-yun.com`。
2. 图像 WebSocket 使用 `appid/api_key/api_secret` 独立签名，只访问 `spark-api.cn-huabei-1.xf-yun.com`。
3. 两套凭据不共用、不互相推导、不写入同一个变量；服务端分别读取，日志只允许记录通道名和状态码。
4. 两类服务都只能由服务端调用。Android 只持有项目网关地址，不持有任何 Provider 凭据。
5. 本地 `model.json` 仅供开发机注入使用，已被 `.gitignore` 忽略；如曾进入任何消息、截图或提交，应在正式联调前轮换。

## 目标架构

```text
Android App --HTTPS、逐次授权的题目/图片请求--> 算法镜云端 API 网关
    --> MaaS Chat / OCR / Vision /（必要时）Embedding + Rerank
    --> 星火图像 WebSocket（QPS 2，独立签名）
    <-- 结构化候选结果；客户端本地校验、学生确认
```

- Debug 可以沿用本地开发服务作为网关；正式 Debug / Trial 通过部署在用户云服务器上的 HTTPS 网关访问。
- 网关职责：请求大小上限、字段白名单、频率与并发限制、超时、取消、Provider 错误脱敏、用量摘要。输入正文、图片和识别全文不写日志，不落盘。
- 图片 / PDF 先由用户在手机裁剪，明确确认后才上传裁剪区域。请求结束立即释放内存；服务端不持久化原图。
- 首次上传前说明服务商、会发送的内容及用途，并给用户逐次确认。拒绝或断网时允许手动录入、查看本机课程和使用确定性算法；不静默切换成本地模型，也不把本地规则结果标成 AI 结果。
- OCR / VLM 可以抽取、整理或推荐课程，但必须先让用户编辑确认；算法结果、轨迹、复杂度、答案与正误由 Kotlin 确定性代码或人工复核。模型不得直接改变课程事实或复习成绩。
- 云端模型不可用时保留现有课程、手动录入、固定示例和规则推荐。

## 网关接口（本轮实现）

| 路径 | 用途 | 关键限制 |
| --- | --- | --- |
| `POST /ai/ocr` | 裁剪图 → 文字 | JSON、base64 图片、≤ 4 MiB 请求体、30 s 超时、模型白名单 |
| `POST /ai/explain` | 课程步骤 → 另一种讲法 / 提示 | 课程 ID 白名单、≤ 8 KiB、结构化 JSON 校验、≤ 2 次并发 / 客户端 |
| `POST /ai/embedding` | 题面 → 向量 | 文本 ≤ 2,000 字、返回维度校验 |
| `POST /ai/rerank` | 查询与候选 → 排序 | 候选 ≤ 20 条、单条 ≤ 500 字 |
| `POST /ai/image` | 图像 WebSocket 通道 | 全局 QPS 2；当前 401 未打通，返回明确不可用 |

所有路径复用 `server/health.py` 的本地服务；生产部署时由同一进程放入 HTTPS 反向代理。响应格式统一为 `{"status":"ok", ...}` 或 `{"status":"error","error":"..."}`，错误信息不包含 Provider 原文、密钥或题面。

## 迁移工作拆分

1. **配置与安全**（本轮）：服务端按 `MAAS_*` / `SPARK_IMAGE_*` 读取配置；MaaS 作为首选 Provider；本地 `model.json` 只作开发注入源并排除出版本库；网关拒绝非白名单模型与非 JSON 请求。
2. **云端 OCR 与题面导入**（本轮）：接入 `/ai/ocr`，手机保留裁剪、预览、逐次确认、编辑、取消和手动录入；移除 Tesseract AAR、`traineddata`、本地识别入口与相应验收断言。
3. **个性化云端解释**（本轮）：用户主动请求时，把课程 ID、步骤、确定性错因交给 `/ai/explain` 生成另一种讲法；返回结构化字段由客户端校验长度与形状，事实仍以本地步骤为准。
4. **课程检索**（后续）：比较关键词规则与 embedding / rerank 对 18 门课程的分类效果；只有明确改善多义和 OCR 噪声时才接入，最终由用户确认目标课程。
5. **移除设备内模型**（本轮）：清理 Gradle 依赖、`app/libs`、assets、许可证、APK 审计脚本和构建文档；确认 APK 内不存在模型文件或本机推理入口；对比迁移前后 APK 体积。
6. **网络与权限**（本轮）：Trial 增加 INTERNET 权限并如实更新权限、隐私和数据流文档；Debug / Trial 共用同一网关协议；核心课程离线可用。
7. **验证与记录**：Mock Server 覆盖结构、大小上限、超时、拒绝、重试、限流、取消和不记录题面；Live API 只在凭据由服务端注入后运行。报告实际 Provider、Model ID、配置来源、样例、耗时和未测项，不输出 Secret。

## 本阶段明确暂缓

- 暂不开展真实学生试用；试用协议和“0 人”历史事实保留，提交前再由用户决定是否启动。
- 暂不接入无明确学习用途的传感器、语音、手写模型、额外聊天入口；embedding / rerank 先做小规模课程检索对比，未证明收益前不作为主流程依赖。
- 不在 APK 中保存任何密钥；不用真实密钥做日志或截图；不把 401 未打通的图像 WebSocket 写成可用能力。
