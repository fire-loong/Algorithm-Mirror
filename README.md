# 算法镜选题与开发方案

## 当前决定

- 赛题一，AI 赋能学习生产力。
- 项目名称采用「算法镜——基于执行轨迹与反例验证的移动端 AI 算法学习系统」。
- 课程学习与竞赛训练并重，保留 AI 模拟面试。
- Android 采用图形与代码联动，结合二维视图和真实场景挑战。
- 主创新聚焦反例搜索与基于操作证据的理解诊断，持续检验其差异化。
- 首批演示覆盖二分查找、链表反转、图的最短路径，二分查找串联主故事。
- 优先支持 C/C++，建议先实现 C++，再依据课程需求补充 C 及其他语言。
- 先开展 5—15 名学生的探索性试用。可以联系教师，目前不将教师参与作为前置条件。

## 文件导览

1. [项目计划书草案](01_项目计划书草案.md)包含初赛计划书所需的项目概述、技术方案和项目计划。
2. [技术研究方案](02_技术研究方案.md)说明算法轨迹、反例搜索、诊断和 AI 的职责。
3. [AI 开发任务书](03_AI开发任务书.md)可按任务逐项交给开发代理，含验收条件与交接提示词。
4. [验证与演示方案](04_验证与演示方案.md)包含学生试用、技术实验、三段演示及答辩准备。
5. [开发提示词](05_GPT-6.2-Sol开发提示词.md)规定阶段顺序和验收条件。
6. [工程与接口约定](docs/architecture.md)和[开发记录](docs/development-log.md)记录当期实现范围。
7. [当前进度与移动端路线](06_当前进度与移动端路线.md)盘点了已实现功能、待开发特色及取舍理由。
8. [课程目录与微课扩展方案](07_课程目录与微课扩展方案.md)规划课程路径、微课内容和算法扩展顺序。
9. [续开发提示词](08_GPT-6.2-Sol续开发提示词.md)供 GPT-6.2 Sol 从现有代码继续分阶段开发。

## 运行 Android 原型

环境需要 JDK 17 或 21、Android SDK Platform 35 与 Build Tools 34.0.0。设置 `JAVA_HOME` 和 `ANDROID_HOME`，或在 Android Studio 中打开当前目录并配置 SDK。应用支持 Android 7.0（API 24）及更新版本。

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.algorithmmirror/.MainActivity
```

在 macOS 或 Linux 上使用 `./gradlew` 执行同样的 Gradle 任务。Wrapper 首次启动会下载 Gradle 8.10.2，也可以用已安装的同版本 Gradle 执行。测试报告在 `app/build/reports/tests/testDebugUnitTest/`，Lint 报告在 `app/build/reports/lint-results-debug.html`。

- **课程目录**提供十一门离线微课，包括 DFS 的递归栈和二叉树的前序、中序、后序遍历，并可直接进入二分查找、链表反转、BFS 与 Dijkstra 完整实验。
- **继续学习**恢复未完成微课及作答。**今日练习**推荐尚未完成的微课，**今日复习**显示到期题并按作答和自评安排下一次。长按桌面图标可直达继续学习或今日复习。[微课、复习与快捷入口](docs/courses.md)
- **复习提醒**默认关闭，可在今日复习主动开启、暂停到明天或关闭。**待学小组件**显示本机到期数量，点按直达今日复习。[设置与桌面操作](docs/courses.md#复习提醒与桌面小组件)
- **分享导入**接收其他应用分享的纯文本和链接，编辑确认后可在首页「本机题面」回看。[导入与清除方式](docs/courses.md#分享导入与本机题面)
- **课程学习**打开正确的闭区间实现，提供 7 种内置示例。点击播放控制或进度条回放，比较步骤支持点击图形预测区间并撤销操作。
- **竞赛训练**提供四道专项练习和内置代码测试。代码测试加载 `[5]`、目标 `5` 的错误版本，参考结果为 `0`，实际结果为 `-1`。切换循环条件后可复测对照 4/7 和 7/7。[竞赛训练流程](docs/training.md)
- **模拟面试**在竞赛训练内进入。支持文字作答、按记录选择追问、运行内置边界测试及查看带证据的反馈。可以跳过追问、修正回答或清除本机记录。[面试操作和验证](docs/training.md#模拟面试)
- **继续二分查找**恢复本机最近一次的用例、循环条件、回放、预测和理解核对，退出应用后仍可继续。横屏可同时查看轨迹和代码，代码支持横向滚动。
- 在实验页选择 **理解核对**，可离线完成边界、区间方向和换题复核，并修改已有作答。Debug APK 可通过本地服务请求候选诊断。[连接方式与模型状态](docs/diagnosis.md)
- **链表反转**展示 `previous`、`current`、`next` 和节点可达性。可点击选择连线并对比保存后继与漏保存的轨迹。
- **图最短路径**在同一张图对比 BFS 与 Dijkstra。可点击选边、修改权重、缩放图形，并查看队列、距离更新和代码联动。[链表与图实验](docs/advanced-labs.md)

更多操作见[真机验收流程](docs/android-verification.md)。部署、异常验收与性能数据见[工程验收记录](docs/engineering-acceptance.md)，依赖来源见[第三方组件](docs/third-party.md)。

## 本地服务健康检查

Android 原型可离线使用。单独启动开发服务需 Python 3.10 或更新版本。

```powershell
python -m server.health
```

在另一个终端执行 `Invoke-RestMethod http://127.0.0.1:8000/health` 查看服务状态。运行 `python -m unittest discover -s tests -v` 执行自动化健康检查测试。

匿名试用版通过 `:app:assembleTrial` 构建，与 Debug 版并存。其安装包为 `app/build/outputs/apk/trial/app-trial.apk`。试用安排、演示和各阶段评审文件见[匿名试用说明](docs/student-trial.md)及[评审材料索引](docs/submission.md)。

## 本地 C++ 测试

在 Windows 的 MSVC x64 Native Tools 环境中，可直接搜索预置错误程序的反例。

```powershell
python -m server.judge find strict-boundary
python -m server.judge find correct --seed 2026 --max-cases 8
```

第一条命令找到数组 `[5]`、目标 `5`，参考输出 `0`，实际输出 `-1`。复制报告中的 `replay_id`，传给 `python -m server.judge replay` 即可精确重跑。输入格式、搜索预算、资源限制及测试命令见 [C++ 本地验证](docs/cpp-verification.md)。

Android 实验使用离线 Kotlin 轨迹。诊断候选和面试追问可配置服务端模型，本地反例搜索通过预置程序命令行使用。学生试用待参与者主动同意后开展。

## 赛事依据

本目录上级的附件 1、附件 6、附件 8 和西南赛区通知分别说明赛题、流程、评分及区域安排。西南赛区通知列出的初赛截止时间为 2027 年 1 月 15 日 18:00，复赛作品提交截止时间为 3 月 26 日 18:00。以赛事官方最新通知为准。
