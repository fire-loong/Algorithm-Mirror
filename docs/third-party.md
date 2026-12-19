# 第三方组件

| 组件 | 来源及许可 |
| --- | --- |
| Gradle 8.10.2 与 Wrapper | [Gradle 源代码与许可](https://github.com/gradle/gradle/blob/v8.10.2/LICENSE)，Apache-2.0 |
| Android Gradle Plugin 8.7.3 | Apache-2.0。[Android 工具构建系统源代码与许可](https://android.googlesource.com/platform/tools/base/+/refs/heads/mirror-goog-studio-main/NOTICE) · [AGP 8.7 兼容要求](https://developer.android.com/build/releases/agp-8-7-0-release-notes) |
| Kotlin 2.1.10 与 Compose 编译插件 | [Kotlin 源代码与许可](https://github.com/JetBrains/kotlin/blob/v2.1.10/license/LICENSE.txt)，Apache-2.0 |
| AndroidX Activity、Compose 和 Material 3 | [AndroidX 源代码与许可](https://android.googlesource.com/platform/frameworks/support/+/refs/heads/androidx-main/LICENSE.txt)，Apache-2.0。Compose 版本通过 BOM 2025.04.01 管理。 |
| Kotlinx Coroutines | [Kotlinx Coroutines 源代码与许可](https://github.com/Kotlin/kotlinx.coroutines/blob/master/LICENSE.txt)，Apache-2.0。由 AndroidX 引入并用于界面异步操作。 |
| JUnit 4.13.2 | [JUnit 4 源代码与许可](https://github.com/junit-team/junit4/blob/r4.13.2/LICENSE-junit.txt)，EPL-1.0。仅用于测试。 |
| Android SDK Platform 35 与 Build Tools | [Android SDK 许可](https://developer.android.com/studio/terms)。由开发环境安装。 |
| Python 3 标准库 | [Python 许可](https://docs.python.org/3/license.html)，PSF License。 |

首页图示、应用图标和实验示例为本项目编写。当前版本的 Debug 诊断与题面识别通过开发端网关按配置访问云端模型，课程推荐是本地规则。Android 不再打包 OCR、视觉、语言、Embedding 或 Rerank 模型，APK 中不存在 `traineddata`、`libtesseract.so` 或模型许可证资产。真实学生试用目前暂缓。

## 云端模型服务

- MaaS 文本、视觉、OCR、Embedding 与 Rerank 由服务端通过 HTTPS 调用，客户端只持有项目网关地址。
- 星火图像 WebSocket 使用独立的 `appid` / `api_key` / `api_secret` 签名，不与 MaaS Bearer 混用。
- 两类凭据只注入服务端环境或本地未跟踪的 `model.json`，不进入 APK、仓库、日志或截图。接口、QPS、额度与有效期见[云端模型接入与迁移任务书](cloud-model-integration.md)。
- 服务端开发依赖 Python 标准库；`/ai/image` 通道在检测到 `websocket-client` 时启用，未安装则返回明确的不可用错误，不影响其他接口。

目标版本不引入任何 Android 端模型。云端不可用时，课程、算法轨迹、复习与手动录入仍可离线使用。
