# 工程结构与接口约定

Android 客户端采用 Kotlin 与 Jetpack Compose，实验状态由本地确定性逻辑生成。Python 标准库提供开发用健康检查、受约束的模型接入和预置 C++ 本地测试工具。[C++ 本地工具的资源限制与使用说明](cpp-verification.md)

## 高层结构与数据流

```mermaid
flowchart LR
  Input[触屏操作与作答] --> State[Kotlin 轨迹与规则]
  Presets[内置示例与审核题库] --> State
  State --> UI[图形、代码、测试及反馈]
  State <--> Local[本机学习记录]
  State -->|逐次确认的题面 / 图片| Gateway[项目云端网关]
  Gateway -->|服务端凭据| Model[云端对话 / OCR / 视觉]
  Gateway -->|结构化结果| UI
  Cpp[Windows 预置 C++ 命令行] --> Result[实际输出、反例与重放标识]
```

客户端缓存二分查找进度、微课进度、复习日期与自评、专项作答和面试文字。轨迹和测试证据来自内置样例。共享数据样例为 `shared/binary-verification-tasks.json`、`shared/interview-questions.json`、`shared/course-lessons.json` 与 `[5]`、目标 `5` 的边界用例。匿名试用包与研发版都只保存本机学习记录，安装及实测配置见[工程验收](engineering-acceptance.md)。

上图描述当前实现：Debug 的既有诊断与题面识别由 Android 主动请求项目网关（开发机为回环服务），网关按服务端配置请求云端模型；课程推荐仍为设备端确定性规则。Android 不持有 Provider 凭据，也不在设备上运行 OCR、视觉或语言模型。网关接口、限流与认证隔离见[迁移任务书](cloud-model-integration.md)。

复习组件和通知从当前安装包的本机复习日期计算到期数量。作答、清除记录和恢复应用会刷新组件。存在复习计划且用户启用提醒或放置组件时，平台 `JobScheduler` 保留一个每小时检查任务，允许系统延期和跨重启恢复。通知设置与最近发送日保存在本机；系统权限和暂停状态在投递前重新检查。[Android JobScheduler](https://developer.android.com/reference/android/app/job/JobInfo.Builder)

分享接收 Activity 从 `ACTION_SEND` 只提取纯文字或 HTTP 链接的字面内容，再交给非导出的题面页。应用不读取分享中的文件 URI，也不打开链接。确认后的题面存入本机学习记录，Debug 和 Trial 各保留一份。未确认的编辑保留在当前页面内存中。[导入操作与清除](courses.md#分享导入与本机题面)

本机题面页另设主动导入入口。系统相机仅获私有缓存中的临时文件 URI，文件选择器仅读用户选择的内容。PDF 由 PdfRenderer 单页渲染，用户裁剪并逐次确认后，裁剪图经 HTTPS 项目网关交给云端 OCR，Android 不再运行识别模型。原图与草稿只用于校对，不写入课程或复习数据。确认后仅保存文字。课程匹配经用户点按后只返回课程类型给首页，课程使用固定的、可验证的样例。断网、拒绝上传或云端失败时保留手动录入。

## 云端模型网关（已实现，Android 迁移进行中）

```mermaid
flowchart LR
  User[用户选题 / 裁剪 / 确认] -->|逐次同意后 HTTPS| App[Android App]
  App -->|请求校验与限流；客户端鉴权待补| Gateway[算法镜云端 API 网关]
  Gateway -->|服务端 Secret| MaaS[MaaS 对话 / OCR / 视觉]
  Gateway -.按检索效果启用.-> Retrieval[Embedding / Rerank]
  MaaS --> Gateway
  Retrieval -.候选检索.-> Gateway
  Gateway -->|结构化候选| App
  App -->|用户校对与本地验证| Local[Kotlin 确定性规则 / 算法轨迹]
  Local --> UI[步骤学习与反馈]
```

目标状态下，Android 不直接请求模型供应商，也不保存供应商凭据。题面或图片只在用户明确确认后上传；服务端限制请求大小、频率、并发和耗时，不记录请求正文、图片或识别全文。模型返回建议 / 候选，用户在设备端校对；算法轨迹、答案与评分继续由本地确定性代码验证。断网时课程、规则推荐、手动录入和算法实验可用，云端模型功能明确不可用。所有模型推理，包括 OCR、视觉、Embedding 和 Rerank，均只在云端运行；本地规则与算法程序不是模型。当前生产 HTTPS 网关尚未部署，网关也还没有客户端鉴权；反向代理公开前需要先补访问控制和配额。

本地服务已在 `server/model_gateway.py` 实现 `/ai/ocr`、`/ai/explain`、`/ai/embedding`、`/ai/rerank` 与 `/ai/image`。凭据优先来自项目根目录 `model.json`（版本库忽略），可被 `MAAS_*` / `SPARK_IMAGE_*` 环境变量覆盖；MaaS Bearer 与图像 WebSocket 的 `appid` / `api_key` / `api_secret` 分属两套认证，不能互换。Android 侧题面识别调用 `/ai/ocr`，微课错答后的「换一种讲法」调用 `/ai/explain`；返回值都经过客户端形状校验，判分与复习仍走本地代码。具体限制、错误码和认证隔离见[云端模型接入与迁移任务书](cloud-model-integration.md)。

## 二分查找规格

- 输入为严格递增的 Int32 数组和 Int32 目标。输出为从零开始的命中下标，缺失时为 `-1`。
- 参考实现使用闭区间 `[left, right]`、条件 `left <= right`。展品中将条件替换成 `left < right` 以复现遗漏最后一个位置的错误。
- 轨迹为顺序排列的不可变状态快照。每步包含步骤序号、动作、代码行、`left`、`right`、`mid`、比较关系和可选最终下标。本地轨迹类型限定为内置二分查找，输入和循环条件随轨迹保存。
- 比较帧解释当前区间。区间缩小帧保留新的有效候选区间，并清除旧的中点与比较关系。返回帧包含确定性结果。
- 图形点击表示预测当前比较后的搜索方向。判定依据同一轨迹状态。交互记录可撤销，回放游标独立支持前进、返回、跳转、重置。

## 后续对象

以下字段供后续接口实现评审，键名为英文，客户端标签与状态说明为中文。

| 对象 | 字段及约束 |
| --- | --- |
| 实验定义 | `id`、`version`、标题、输入约束、代码行、支持的模式。版本限定回放语义。 |
| 轨迹事件 | `experiment_id`、`step`、`action`、`code_line`、`variables`、`structure`、`source`。步骤按一次运行从零连续编号。 |
| 操作证据 | `id`、`run_id`、`step`、选项、判定、撤销状态。可通过运行与步骤定位原始操作。 |
| 代码提交 | `id`、`experiment_id`、`language`、代码版本、任务状态。仅在具备验证过的隔离能力时接收自定义执行。 |
| 测试结果 | `case_id`、`input`、`expected`、`actual`、`status`、`replay_id`。本地搜索已输出输入、参考值、实际值、执行状态、预算和重放标识。 |
| 诊断事实与候选 | `observed_facts`、`candidate_causes`、`evidence_refs`、`next_question`、`confidence`、`unresolved`。执行事实由确定性程序提供。 |
| 学习记录 | `id`、实验版本、进度、证据引用、可纠正状态。由用户查看、纠正或删除。 |

本地开发监听 `127.0.0.1:8000`。`GET /health` 返回服务状态。`POST /diagnosis` 对区间操作、内置测试条件和当前验证任务作答进行复算，并返回事实、引用和下一道核对题。`POST /interview-followup` 只接收阶段与预置追问题号，面试记录由 Android 在本机保存。请求仅在本次计算中使用。[学习证据与理解核对](diagnosis.md) · [竞赛训练与面试](training.md)
