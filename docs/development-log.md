# 开发记录

## 01 · 工程审查与接口约定

- 依据 [开发提示词](../05_GPT-6.2-Sol开发提示词.md) 和 [AI 开发任务书](../03_AI开发任务书.md) 的 T01、T02，首轮交付离线 Android 二分查找实验。
- 本地起点为六份 Markdown 方案。GitHub 和 Gitee 在开始时均为空仓库，采用 `main` 分支分阶段提交。
- 环境发现 JDK 21、Android SDK 和 Gradle 8.10.2 缓存。初次 `adb devices -l` 未列出设备，模拟器加速检查未通过，后续独立验证软件模式或实体设备。
- 决策见 [首轮工程与接口约定](architecture.md)。本检查点添加本地健康检查及 HTTP 集成测试，Android 工程随同原型形成下一检查点。
- `python -m unittest discover -s tests -v` 通过 2 项集成测试，覆盖健康检查与未知路径的 JSON 响应。 `git diff --check` 通过。

## 02 · Android 二分查找原型

- 保留 [首轮提示词](../05_GPT-6.2-Sol开发提示词.md#第一阶段提示词)为实现依据。首页提供课程学习、竞赛训练和继续入口。数组、变量、比较说明和源代码高亮共享同一条轨迹，图形预测记录可查看及撤销。
- 竞赛训练使用 Kotlin 运行与屏幕上 C++ 示例等价的内置模型。严格小于条件在 `[5]`、目标 `5` 的输入上返回 `-1`，修正后返回 `0`。内置边界测试从 4/7 提高到 7/7。
- 构建使用 Windows、JDK 21、Gradle 8.10.2、Android SDK 35 和 Build Tools 34.0.0。为支持当前中文路径，启用 AGP 路径检查例外。首次 Wrapper 下载超时，改用本地已安装的同版本 Gradle。首次 Lint 因 Android 测试类路径缺少 AndroidX Core 1.13.0 失败，在线补包也未成功，随后统一应用与测试类路径使用 AndroidX Core 1.15.0。
- `gradle.bat --offline --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` 构建成功，8 项 JVM 单元测试通过，覆盖 1,152 次线性搜索对照、区间更新、回退和预测撤销。补齐新旧 Android 的备份规则后，Lint 无问题。Debug APK 签名核验通过。APK、测试和 Lint 报告路径见 [README](../README.md)。
- 本次 Debug APK 的 SHA-256 为 `0b83618ffbcd5ed961868ec421a9ae72dc93b9686e77eef45e49c7b5c5574181`。 `python -m unittest discover -s tests -v` 复跑通过 2 项，`python -m compileall -q server tests` 通过。
- `adb devices -l` 未获得可用设备。唯一出现的离线连接重连后消失。模拟器无硬件加速，系统镜像下载未成功，未取得设备实操或界面截图。设备验收使用 [重复操作流程](android-verification.md)。
