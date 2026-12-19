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

首页图示、应用图标和实验示例为本项目编写。当前版本的 Debug 诊断可通过开发端服务按配置访问云端模型，课程推荐是本地规则；Android OCR 仍使用下列随包组件。用户已决定将所有模型推理统一迁移到云端。完成云端 OCR 验收后，应从依赖、APK、许可证资产和审计脚本中删除本地 OCR 组件；本节保留当前版本来源，供核对旧包和迁移前基线。真实学生试用目前暂缓。

## 当前版本：设备内题面识别（待云端迁移后移除）

- [Tesseract4Android 4.9.0](https://github.com/adaptech-cz/Tesseract4Android/tree/4.9.0) 的标准单线程 AAR 原样归档于 app/libs，内含 Tesseract 5.5.1。来自 [JitPack 构件](https://jitpack.io/cz/adaptech/tesseract4android/tesseract4android/4.9.0/tesseract4android-4.9.0.aar)，已对照发布 SHA-1。SHA-256 为 `bce5d6413a1a5ae3d7240033fbbc851ba3217d0a08d9769400e17a077f42cb2a`。
- [tessdata_fast 4.1.0](https://github.com/tesseract-ocr/tessdata_fast/tree/4.1.0) 的 eng、chi_sim 模型原样随包分发。官方 Git 对象分别为 `bbef4675053b5b468cdb477053e28b1c698ba08e`、`388bac276d033d06e5ed5ba7a7ad14ae58f97dab`。引擎、封装及模型采用 Apache-2.0。
- This software is based in part on the work of the Independent JPEG Group. AAR 集成 libjpeg 9f、Leptonica 1.85.0 和 libpng 1.6.48。归属和许可随 APK 的 [assets/licenses](../app/src/main/assets/licenses) 提供。
- 引擎最低 API 21，项目最低 API 24。包含 arm64-v8a、armeabi-v7a、x86、x86_64。本地模型无需按需下载，不依赖 Google 服务。代价是 APK 增大，第一次识别在应用私有目录再复制约 6.3 MiB 的模型。更新时须同步核验构件、许可证、模型和设备测试。

目标版本不引入任何 Android 端 OCR、视觉、语言、Embedding 或 Rerank 模型。模型通过服务端环境 / Secret Store 访问云端供应商；供应商凭据不得进入 APK、客户端配置、仓库、截图或日志。删除本节所列组件须以云端流程、离线手动降级和 APK 审计通过为前提，并在变更后更新依赖清单与构建基线。
