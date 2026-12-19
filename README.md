# 算法镜

「算法镜」是面向算法学习与竞赛训练的 Android 项目。通过可复现的算法执行轨迹、交互式微课、反例验证和本机复习，帮助学生观察并核对算法过程。

## 当前状态

[移动端评审与三分钟演示](docs/mobile-acceptance.md)汇总 16 课、推荐、迁移前的离线识别基线、设备数据及验收缺口。[匿名试用单](docs/student-trial.md)作为未来可能使用的协议保留；用户当前暂缓真实学生试用，尚无试用结果。

六阶段续开发已落地：课程目录、复习与快捷方式、八门新增算法微课、可选通知与桌面小组件、文本与链接分享导入。在最小堆样板基础上新增并查集、Kruskal、lower_bound 和拓扑排序，目录共有 16 门离线微课。现支持本机拍照、图片及 PDF 单页识别，校对后可选择对应课程。

当前功能、验证证据、限制及下一步见[当前项目状态](docs/current-status.md)。下一阶段按[云端模型接入与迁移任务书](docs/cloud-model-integration.md)推进：模型统一通过云端服务运行，真实学生试用暂缓。后续协作先读该文件，再按任务读取对应指南；无需默认通读完整开发历史。

后续移动端优先的算法课程、个性化学习与 OCR 阶段安排见[移动端个性化算法学习路线图](docs/mobile-first-learning-roadmap.md)。

堆课历史范围见[移动端样板与堆/优先队列任务书](docs/next-stage-brief.md)。

## 功能

- 离线课程目录、16 门微课、断点续学、可解释的本机推荐、技能自评、变式与间隔复习。
- 二分查找、链表反转、BFS 与 Dijkstra、栈、队列、排序、DFS、树和最小堆的交互实验。
- 在「连通性与最小生成树」点选节点对、跟踪路径压缩，再逐边判断 Kruskal 是否成环。[两分钟演示](docs/courses.md#两分钟演示)
- 用户开启后才运行的复习通知、Android 快捷方式及待学桌面组件。
- 从其他应用接收纯文本或链接；当前版本也支持本机 OCR 预览、编辑与确认。OCR 云端迁移尚未完成，当前 APK 仍包含 Tesseract 和识别模型。
- 竞赛训练、C++ 反例搜索、基于执行证据的理解诊断与模拟面试。
- 当前 Debug 版可连接电脑上的本地开发服务；当前 Trial 版不声明网络权限并可离线使用。云端模型迁移后，AI / OCR 功能需联网访问项目网关，核心课程与确定性算法功能仍应离线可用。

## 文档入口

- [当前项目状态与验证边界](docs/current-status.md)
- [课程、复习、提醒、小组件和分享导入操作](docs/courses.md)
- [真机验收步骤](docs/android-verification.md)
- [系统结构与数据流](docs/architecture.md)
- [云端模型接入与迁移任务书](docs/cloud-model-integration.md)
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

构建后执行 `python -X utf8 tools/verify_mobile.py`，使用 Android Build Tools 34.0.0 检查两个 APK 的签名、版本、权限、完整性、课程和当前打包的本机 OCR 资源，并读取刚生成的单测与 Lint 报告。云端迁移移除本机模型后，应相应更新脚本基线和验收方式。

Debug APK 输出至 `app/build/outputs/apk/debug/app-debug.apk`，Trial APK 输出至 `app/build/outputs/apk/trial/app-trial.apk`。测试和 Lint 报告在 `app/build/reports/`。

Android 实验和课程内容可离线使用。开发服务需要 Python 3.10 或更新版本：

```powershell
python -m server.health
python -m unittest discover -s tests -v
```

本地服务同时是云端模型网关，提供 `/ai/ocr`、`/ai/explain`、`/ai/embedding`、`/ai/rerank` 与 `/ai/image`。模型参数优先读取项目根目录 `model.json`（已被版本库忽略），也可用 `MAAS_*` / `SPARK_IMAGE_*` 环境变量覆盖；MaaS Bearer 与星火图像 WebSocket 的 `appid` / `api_key` / `api_secret` 是两套独立认证。接口、QPS、额度、有效期和认证隔离见[云端模型接入与迁移任务书](docs/cloud-model-integration.md)。

本机 C++ 反例搜索需要 Windows MSVC x64 开发环境：

```powershell
python -m server.judge find strict-boundary
```

具体输入、结果和限制见 [C++ 验证说明](docs/cpp-verification.md)。参赛材料的匿名检查和实际试用状态见 [评审材料索引](docs/submission.md)。
