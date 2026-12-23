# 算法镜

「算法镜」是面向算法学习与竞赛训练的 Android 项目。通过可复现的算法执行轨迹、交互式微课、反例验证和本机复习，帮助学生观察并核对算法过程。

## 当前状态

[移动端评审与三分钟演示](docs/mobile-acceptance.md)保留迁移前设备基线及验收缺口；当前课程操作以[课程目录与微课](docs/courses.md)为准。[匿名试用单](docs/student-trial.md)作为未来可能使用的协议保留；用户当前暂缓真实学生试用，尚无试用结果。

六阶段续开发已落地：课程目录、复习与快捷方式、八门新增算法微课、可选通知与桌面小组件、文本与链接分享导入。课程体系随后加入并查集、Kruskal、lower_bound、拓扑排序、滑动窗口、0-1 背包、前缀和与差分数组、单调栈、零钱兑换、区间调度、回溯子集、最长公共子序列、单调队列、KMP 字符串匹配和 Trie 前缀树，目录共有 28 门离线微课。首页按先修关系和复习状态生成 2–3 项「今日路径」，含手动没掌握 / 继续练习排序、跳过计数与暂停恢复；全部 28 类课程的换题练习都使用轨迹驱动、按结构可视化的步骤预测。现支持本机拍照、图片及 PDF 单页采集，裁剪图经用户逐次确认后上传云端 OCR，校对后可选择对应课程。

当前功能、验证证据、限制及下一步见[当前项目状态](docs/current-status.md)。云端网关、Android 云端 OCR 与错答换讲法已接入，设备内模型已移除；[云端迁移真机验收](docs/device-cloud-acceptance.md)已通过。用户当前希望继续强化算法互动和个性化练习，范围见[功能开发下一阶段任务书](docs/functional-next-stage.md)；部署上线与真实学生试用暂缓。云端模型的既有接口与限制仍见[云端模型接入与迁移任务书](docs/cloud-model-integration.md)。

后续移动端优先的算法课程、个性化学习与 OCR 阶段安排见[移动端个性化算法学习路线图](docs/mobile-first-learning-roadmap.md)。

堆课历史范围见[移动端样板与堆/优先队列任务书](docs/next-stage-brief.md)。

## 功能

- 离线课程目录、28 门微课、断点续学、先修校验的今日路径、可解释的本机推荐、技能自评、结构化步骤可视化、变式与间隔复习。
- 二分查找、滑动窗口、链表反转、BFS 与 Dijkstra、栈、队列、排序、DFS、树、最小堆和 0-1 背包的交互实验。
- 在「连通性与最小生成树」点选节点对、跟踪路径压缩，再逐边判断 Kruskal 是否成环。[两分钟演示](docs/courses.md#两分钟演示)
- 用户开启后才运行的复习通知、Android 快捷方式及待学桌面组件。
- 从其他应用接收纯文本或链接；本机完成图片 / 相机 / PDF 采集与裁剪，经用户逐次确认后上传云端 OCR，识别文字可编辑、确认或取消，失败时手动录入。
- 微课检查题答错后可请求云端「换一种讲法」；只发送题内事实与本地判定，讲解标注为参考，判分与复习仍由本地确定性代码负责。
- 竞赛训练、C++ 反例搜索、基于执行证据的理解诊断与模拟面试。
- Debug 与 Trial 都只通过网络访问项目网关，APK 不包含 Tesseract、`traineddata` 或其他本地模型；核心课程、算法轨迹与手动录入仍可离线使用；[云端迁移真机验收](docs/device-cloud-acceptance.md)已通过。

## 文档入口

- [当前项目状态与验证边界](docs/current-status.md)
- [课程、复习、提醒、小组件和分享导入操作](docs/courses.md)
- [真机验收步骤](docs/android-verification.md)
- [系统结构与数据流](docs/architecture.md)
- [云端模型接入与迁移任务书](docs/cloud-model-integration.md)
- [功能开发下一阶段任务书](docs/functional-next-stage.md)
- [开发阶段记录](docs/development-log.md)
- [竞赛评审材料索引](docs/submission.md)
- [项目计划书草案](01_项目计划书草案.md)、[技术研究方案](02_技术研究方案.md)、[AI 开发任务书](03_AI开发任务书.md)、[验证与演示方案](04_验证与演示方案.md)

## 构建与验证

需要 JDK 17 或 21、Android SDK Platform 35 和 Build Tools 34.0.0。用 Android Studio 打开项目目录，或在 PowerShell 执行：

```powershell
if (Test-Path .local/sdk/platforms/android-35/android.jar) {
    $env:ANDROID_HOME = $env:ANDROID_SDK_ROOT = (Resolve-Path .local/sdk).Path
}
.\gradlew.bat --offline --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleTrial :app:testTrialUnitTest :app:lintTrial
```

构建后执行 `python -X utf8 tools/verify_mobile.py`，使用 Android Build Tools 34.0.0 检查两个 APK 的签名、版本、权限、完整性、28 门课程资产，并确认包内不存在 Tesseract、`traineddata` 或 `/ocr/` 资源，同时读取刚生成的单测与 Lint 报告。Trial 与 Debug 都声明 INTERNET；Trial 不配置明文流量，只能访问 HTTPS 网关。

Debug APK 输出至 `app/build/outputs/apk/debug/app-debug.apk`，Trial APK 输出至 `app/build/outputs/apk/trial/app-trial.apk`。测试和 Lint 报告在 `app/build/reports/`。

Android 实验和课程内容可离线使用。开发服务需要 Python 3.10 或更新版本：

```powershell
python -m server.health
python -m unittest discover -s tests -v
```

本地服务同时是云端模型网关，提供 `/ai/ocr`、`/ai/explain`、`/ai/embedding`、`/ai/rerank` 与 `/ai/image`。模型参数优先读取项目根目录 `model.json`（已被版本库忽略），也可用 `MAAS_*` / `SPARK_IMAGE_*` 环境变量覆盖；MaaS Bearer 与星火图像 WebSocket 的 `appid` / `api_key` / `api_secret` 是两套独立认证。接口、QPS、额度、有效期和认证隔离见[云端模型接入与迁移任务书](docs/cloud-model-integration.md)。

正式包用 `-PcloudBaseUrl=https://<你的网关>` 指定 HTTPS 网关；默认 `http://127.0.0.1:8000` 只用于本地 Debug 的 `adb reverse` 回环。Trial 不允许明文流量，配置为 `http://` 时会失败并走手动录入。

本机 C++ 反例搜索需要 Windows MSVC x64 开发环境：

```powershell
python -m server.judge find strict-boundary
```

具体输入、结果和限制见 [C++ 验证说明](docs/cpp-verification.md)。参赛材料的匿名检查和实际试用状态见 [评审材料索引](docs/submission.md)。
