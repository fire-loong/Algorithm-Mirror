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

## 03 · Android 真机验收

- 设备为 V2352A，Android 16，ADB 报告屏幕为 1260 × 2800 像素、560 dpi。APK 对应提交 `d864bca`，校验值与上一阶段记录一致。
- `adb install -r app/build/outputs/apk/debug/app-debug.apk` 返回 `Success`。 `adb shell am start -W -n com.algorithmmirror/.MainActivity` 返回 `Status: ok`。随后用 ADB 输入手势与 UI Automator 核对真实应用界面。
- 竖屏通过首页三个入口、数组与变量联动、代码行高亮、上一步与下一步、拖动进度条、重置、播放暂停、继续实验，以及区间预测记录和撤销。[竖屏回放截图](screenshots/phone-replay.png)
- 在竞赛训练中回放了单元素反例 `[5]`，目标为 `5`。改动循环条件后点击「运行边界测试」，实测返回值从 `-1` 变为 `0`，应用内测试从 4/7 提升到 7/7。[修复后的真机复测截图](screenshots/phone-tests.png)
- 在示例菜单分别回放空数组、单元素未命中、首元素命中、尾元素命中和目标不存在，终止步骤的返回值依次是 `-1`、`-1`、`0`、`3`、`-1`。
- 横屏进入双栏，保留单元素实验、修正后的条件和第 2 步，右侧代码仍高亮第 3 行。横向滑动代码时，左侧的实验状态保持一致。旋转测试结束后恢复设备原有旋转设置。[横屏双栏截图](screenshots/phone-landscape.png)

## 04 · 预置 C++ 编译与测试（T03）

- 依据 [第二阶段开发提示词](../05_GPT-6.2-Sol开发提示词.md) 和 T03，在 Windows 上使用 Visual Studio 的 MSVC x64 工具链 14.52.37025。当前没有可用的 WSL 发行版，本机命令路径中未发现 Docker 和 Podman。选用 Windows 作业对象限制受信任的编译与程序进程树。文件系统和网络隔离尚未验证。
- `python -m server.judge check strict-boundary` 编译并执行预置错误程序，输入 `[5]`、目标 `5`，参考下标为 `0`，实际为 `-1`，结果为 `wrong_answer`。
- 在 MSVC 开发环境运行 `python -m unittest discover -s tests -v`，12 项通过。覆盖成功、编译失败、错答、运行异常、超时、超输出限额、超 128 MiB 作业内存分配、预置标识约束及原有健康检查。操作与配额见 [本地 C++ 编译与验证](cpp-verification.md)。

## 05 · 搜索、缩减与重放（T04）

- `python -m server.judge find strict-boundary` 在第 3 个边界用例找到数组 `[5]`、目标 `5` 的错答，参考输出 `0`，实际输出 `-1`。缩减阶段检查了 1 次删除，空数组无法复现。用原报告的 `replay_id` 重跑，编译和执行结果一致。
- `python -m server.judge find correct --seed 2026 --max-cases 8` 实际执行 4 个边界用例和 4 个随机用例，报告 `not_found`。另在真实 C++ 集成测试中，将 `[1,3,5,7,9]`、目标 `9` 的失败输入缩减为 `[9]`、目标 `9`，仍得到错答。
- 在 Windows、Python 3.13.5 和 MSVC 环境运行 `python -m unittest discover -s tests -v`，20 项全部通过。另用终端实际执行 `find`、`replay` 和正确版本的预算搜索，检查原结果及重放报告一致。 `python -m compileall -q server tests` 与 `git diff --check` 通过。入口和预算说明见 [本地 C++ 编译与验证](cpp-verification.md)。

## 06 · 学习证据和理解核对（T05）

- 依据 [第三阶段开发提示词](../05_GPT-6.2-Sol开发提示词.md) 先实现确定性证据层。服务端复算比较步骤和单元素测试，验证任务覆盖闭区间边界、区间方向和换题复核。用户重新提交或撤销后重算事实引用，结论保持待确认。
- 在 MSVC 环境运行 `python -m unittest discover -s tests -v`，27 项通过。新增覆盖边界与方向事实、偶发操作候选、回答纠正、无效记录、JSON 请求及请求大小限制。[接口与验证说明](diagnosis.md)

## 07 · AI 结构化候选与规则降级（T05）

- 在服务端通过 OpenAI Responses API 请求结构化候选排序。仅发送已有候选可引用的缩减证据。模型返回的编号受本地约束，执行事实、下一题和证据充足程度由程序给出。[接口规范和配置](diagnosis.md)
- MSVC 环境运行 `python -m unittest discover -s tests -v`，33 项通过，1 项在线集成测试默认跳过。模拟响应覆盖合法排序、伪造引用、无效 JSON、拒答和超时。HTTP 集成覆盖模型未配置时继续返回本地验证任务。
- 显式启用 `RUN_LIVE_MODEL_TEST=1`，使用本次环境已有凭据和合成示例调用实际接口。服务返回 HTTP 401，在线成功路径验收未通过。规则路径与模拟模型测试通过。

## 08 · Android 理解核对（T05）

- 二分查找实验增加「理解核对」。Android 与服务端读取同一套任务模板，Android 使用本地算法轨迹核对答案。作答可在同一实验内查看与修改。
- 使用本机 Gradle 8.10.2 运行 `gradle.bat --offline --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`。首次 Lint 提示回环域名节点缺少 `includeSubdomains`，补全后复跑成功。11 项 JVM 测试通过，Lint 无问题，Debug APK 签名通过。Release 合并清单验证未引入 Debug 回环网络配置。
- Debug APK 的 SHA-256 为 `4a2a26249674fd2fe7824d76fe7f3e453a34121bfcc85921f04130810df5384e`。V2352A（Android 16）唤醒后覆盖安装成功。实测离线完成三题、看到错答反馈并更正答案。通过临时 `adb reverse` 连通本地服务，无密钥时返回规则反馈及单元素证据，验证后已移除本次转发。[真机验收截图](screenshots/phone-diagnosis.png)

## 09 · 讯飞接口验证与诊断补验

- 对提供的接口使用合成文本与图像。三款星火文本、三款 OCR、一款向量和一款重排样例通过。MaaS 星火视觉未识别本次颜色标记，独立 WebSocket 两次返回 HTTP 401 签名不匹配。[模型结果与运行方式](spark-verification.md)
- 通过 `MODEL_PROVIDER=xfyun-maas` 接入 `spark-x2.6`。MaaS 和 OpenAI 分别读取各自的服务端密钥。候选 JSON 仍由本地检查证据引用。
- 在 MSVC 环境运行完整后端套件，35 项通过，在线测试默认跳过。使用环境中的本次 MaaS 凭据显式执行在线集成测试，最终请求通过。7 项模型适配测试复跑通过，涵盖凭据隔离和截断处理。

## 10 · 链表反转实验（T06）

- Android 增加独立链表实验。连线、指针、可达性与 C++ 示例高亮由同一份轨迹计算，支持从步骤回退和点击改链。保存后继与漏保存两种模式使用同一数组。
- 打包、签名、11 项原 Android 测试及 4 项新增测试通过，Lint 无问题。V2352A（Android 16）实测拒绝错误连线、漏保存时实际标记三个失联节点、回退恢复以及正确播放到 `11 → 8 → 5 → 2`。[链表验收步骤](advanced-labs.md)

## 11 · BFS 和 Dijkstra 对比实验（T06）

- 新增固定三节点图及可编辑的非负边权。参考轨迹分别使用 FIFO 和优先队列，显示距离更新、队列内容、选中的边和终止路径。支持回退、图形缩放及触屏选边。
- 在 Windows 使用 Gradle 8.10.2 执行 `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug`，构建成功、20 项 Android 单元测试全部通过、Lint 无问题，APK 签名通过。本次 Debug APK 的 SHA-256 为 `1761d7948ad449238cacead5d2d63047cb9ffc6d09926858c27f9fa8cc248751`。
- V2352A（Android 16）实测从 100% 放大到 120% 再缩回，点击图中 A—C 后将权重加到 2 再改回 1。BFS 得到 `A → B`，回退并重放结果一致。Dijkstra 得到 `A → C → B`，权重和为 2。[操作与真机证据](advanced-labs.md)

## 12 · 竞赛专项练习（T07）

- 首页「竞赛训练」现打开训练入口，包含边界条件、算法选择、复杂度及首个大于等于目标的变式。保留原有内置代码测试，新增本机作答统计与删除入口。[竞赛训练流程](training.md)
- 使用 Gradle 8.10.2 执行 `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug`，22 项 Android 测试通过，Lint 无问题，APK 签名通过。首次真机流式安装超时，后续验收记录见本阶段后续检查点。

## 13 · 模拟面试与安装复验（T07）

- 新增理解题意、提出方案、测试边界、复杂度说明和反馈。文字回答仅在本机保存，修改主回答会废弃依赖该回答的旧追问。边界反馈引用内置程序实际运行的结果。删除入口覆盖训练、面试和当前实验记录。
- 共用模型传输支持从预置题库选择追问。`POST /interview-followup` 只接受阶段和建议题号，模型失败时保持本地追问。实际 MaaS 在线集成使用合成输入，AI 追问与原诊断两项均通过。
- 完整 MSVC 后端回归首次发生一项预置 C++ 执行超时。独立复跑结果为 39 项通过，在线项默认跳过，`compileall` 通过。
- ADB 非流式安装已传输 APK，但 Android 安装会话未完成。回收本次挂起会话后，将 APK 放入手机下载目录并交给系统安装器。V2352A（Android 16）的安装时间刷新到 2026-12-17 10:03，设备 APK SHA-256 为 `4067ade6341fde17d78d74f6c2e4303ad09128b2639bc2438c1835e1c928d277`。[操作与服务端配置](training.md)
- 真机完成四道专项练习，核对错答更正、原有边界代码测试及应用重启后的作答恢复。模拟面试通过四阶段文字作答、跳过追问、反馈查阅、修改回答后重新选择追问和取消删除。运行 `left < right` 的边界组通过 4/7，反馈页引用了单元素测试的参考值与实际值。[边界测试截图](screenshots/phone-interview-boundary.png) · [反馈截图](screenshots/phone-interview-feedback.png)
- 去掉一处冗余空值判断后重新构建，25 项 Android 单元测试通过，Lint 无问题，APK 签名通过。最终 Debug APK 的 SHA-256 为 `b17bb3200b0ce50fe8f903b7c6583d2b7c11bb0660d17822994ecc04c57cf03c`。

## 14 · 断点续学与工程验收（T08）

- 最近一次二分查找的案例、回放、预测、边界测试条件和理解核对作答存入本机。恢复预测时按对应比较帧重算正确选项。调试版区分本地服务不可达、连接超时和模型超时，并保留离线任务。
- Gradle Debug APK 构建成功，26 项 JVM 单元测试通过，Lint 无问题。V2352A（Android 16）实测重启恢复、断开服务后的提示和 4/7 到 7/7 的边界测试对照。[设备性能、网络正文与部署](engineering-acceptance.md)
- Windows 回环服务在接收大请求时关闭连接，曾令客户端未读到 413。修复后重新发出 100 个超限请求，均收到完整 413。MSVC 环境通过 39 项后端测试，2 项在线测试按默认配置跳过，`compileall` 通过。

## 15 · 匿名试用包与评审材料（T09）

- 独立试用包 `com.algorithmmirror.trial` 使用离线流程。禁用了试用版的 VCS 构建元数据，备份规则明确排除学习偏好文件。合并后的 APK 无互联网权限、调试标记或项目远端地址。
- `:app:assembleTrial :app:testTrialUnitTest :app:lintTrial` 通过。试用版 26 项 JVM 测试通过，Lint 无问题。签名核验通过。APK 为 6,967,838 B，SHA-256 为 `d475a73c9541a224d5fdf985b2bad063b07da6c6078f5fa94a7fce23eac7fbdc`。
- 对照区域赛通知的匿名要求整理计划书、设计分析、技术研究、开发测试文档和演示步骤。匿名学生试用协议及空白记录字段已准备，尚无学生参与记录。[评审材料](submission.md) · [试用说明](student-trial.md)
- 真机安装试用 APK 后核对安装散列，确认可与 Debug 版并存。用内置题作答并保存测试和面试后，实际确认删除。试用版重新启动后，专项练习和面试作答均为零，二分查找恢复至常规案例第 1 步。Debug 安装包散列保持一致。
- 在同一试用版复验三类实验。二分边界代码由 4/7 提升到 7/7，链表漏保存后展示三个失联节点，正确模式得到 `11 → 8 → 5 → 2`。BFS 得到 `A → B`，Dijkstra 得到 `A → C → B`。录制三个场景的实际运行，裁掉系统状态栏和导航栏并标记开发者演示。[演示视频](demo/algorithm-mirror-demo.mp4)

## 16 · 移动端与课程扩展计划（2026-12-17）

- 只读查看现有 Android、服务端、文档和真机截图。确认已有离线实验、二分查找/链表/BFS/Dijkstra、触屏操作、训练、面试与本机进度。当前没有学生试用记录。开发日志中已有构建和真机结果，本次没有重新构建或运行测试。
- 当前目录没有 Git 元数据，因此本次无法核对分支和提交历史。
- 新增 [进度盘点与移动端路线](../06_当前进度与移动端路线.md)、[课程目录与微课扩展方案](../07_课程目录与微课扩展方案.md)和[续开发提示词](../08_GPT-6.2-Sol续开发提示词.md)。建议先做离线课程目录、微课、今日练习和新算法，再评估快捷方式、桌面小组件、通知、文字分享与 OCR。

## 17 · 课程目录与三门离线微课（续开发第一阶段）

- 在 Git 的 `main` 分支从 `d6613d7` 继续开发。保留第 16 节及 06–08 号方案原文。复用 Android 现有依赖、三套确定性算法轨迹、离线资产加载和本机学习记录。
- 首页增加继续学习、今日练习和课程目录。目录按三类主题呈现已核验微课，分别直达二分查找、链表反转、BFS 与 Dijkstra 完整实验。`shared/course-lessons.json` 使用内容包版本及每课版本记录题目、来源和许可，正确答案由原算法计算。
- 首批微课对应单元素闭区间、改链前保存后继和路径目标差异。每课在实际运行两种模式后开放检查题。作答、重做、恢复和课程单独清除使用本机记录。保留训练中的全量学习记录删除入口。[操作说明](courses.md)
- 用 Windows、JDK 21、SDK 35 和 Gradle 8.10.2 执行 `gradle.bat --offline --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleTrial :app:testTrialUnitTest :app:lintTrial`，最终构建成功。Debug 与 Trial 各通过 32 项 JVM 测试，其中 6 项覆盖微课结果和进度。两个 Lint 报告均为 0 错误，各 1 条现有 Kotlin 版本更新提示 `GradleDependency`。两个 APK 均通过签名校验，课程资产与仓库 JSON 一致。
- 合并清单确认 Debug 仍使用本地服务所需的网络配置，Trial 仍为独立包 `com.algorithmmirror.trial`，无互联网权限及调试标志。本阶段没有新增权限、第三方依赖或后台任务。Debug APK SHA-256 为 `fe267ce351ae5d7f972fb51a4b42bd1bfc22faca7b318b28d75f24b8a0e0823a`，Trial 为 `360336cefd5c3ea0fa78a2ac692cc22bde5a3896f7e77198fd2953ceefe70e62`。
- 在 V2352A（Android 16）覆盖安装并核对 Trial APK 散列。在模拟 320 dp 竖屏下验证首页入口、二分微课操作、强制停止后的继续学习及错答更正。没有启动本地服务或配置 ADB 转发，三门微课均实测完成，其中图微课在横屏完成。
- 从目录实际进入四种实验入口，核对 BFS 与 Dijkstra 初始模式以及 Dijkstra 横屏代码双栏。完成三课后首页显示复盘建议。验证单课重做和单独清除课程进度，重启后课程完成数仍为 0/3。验收后恢复设备尺寸与旋转设置。[复验步骤](android-verification.md#离线微课验收)
- 当前阶段完成后停在 App 内练习。到期复习、自评间隔规则和桌面快捷方式属于第二阶段。

## 18 · 本机复习与 Android 快捷方式（续开发第二阶段）

- 在 `937be41` 上实现今日复习。读取既有微课检查作答，升级时一次性加入队列。新课堂作答按对错进入当天或次日，已自评的题遵循现有日期。复习答对时按「仍不熟」「有点犹豫」「已掌握」安排 1、3、7 天后，错答一律次日。到期日按设备时区计算。
- 首页每日建议可关闭，主动打开复习队列的入口保留。清除复习记录会保留微课作答和建议设置，重启也不会重新导入已清除的记录。全量学习数据删除涵盖复习。安卓应用首次打开后通过系统快捷方式服务发布继续学习与今日复习，两个包分别打开各自的 Activity。[规则与操作](courses.md#今日复习)
- Windows、JDK 21、SDK 35 和 Gradle 8.10.2 执行 `gradle.bat --offline --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleTrial :app:testTrialUnitTest :app:lintTrial` 成功。Debug 与 Trial 各 37 项 JVM 测试通过，新增 5 项覆盖迁移、计划更新、日期边界及清除后的空队列。两版 Lint 各 0 错误、1 条现有 Kotlin 版本升级提示。
- 两个 APK 通过签名校验。合并清单核对 Debug 回环网络配置及 Trial 独立包，Trial 无互联网权限。两版均无通知权限和 WorkManager 组件。Debug SHA-256 为 `96c7d79eb09c0a796d11690ec6511cf7fab7daee0618c147d381e7e2ff135512`，Trial 为 `62173cd947b051fa941392716212b9ba1e6115737a4facf0253436b020244ed6`。
- 在 V2352A（Android 16）覆盖安装并核对两个 APK 散列。Trial 以冷启动打开续学和空复习页，关闭建议后首页隐藏推荐，今日复习仍可打开。微课错答当天入队，复习答对并选择「已掌握」后，题目移至 7 天后的计划。实测从已有微课页面接收今日复习的热启动 Intent。
- 重启后 Trial 的 7 天计划及关闭建议的设置仍可查看。Debug 的队列仍为空，且建议保持开启。清除 Trial 复习记录再重启，队列为空，原微课选项仍在。再次提交后复习答错，即使自评「已掌握」也安排次日。Android ShortcutService 显示 Debug 和 Trial 各自注册两个动态快捷方式，均指向本包 Activity。
- 在手机启动器的应用列表长按两个包的图标，均看到「继续学习」和「今日复习」。强制结束进程后，实点 Trial 的「今日复习」及 Debug 的「继续学习」，各自冷启动到指定页面。[复验步骤](android-verification.md#复习与桌面快捷入口验收)

## 19 · 栈、队列与冒泡排序（续开发第三阶段第一批）

- 在 `0e84c13` 上增加三个独立的确定性轨迹及课程单元。括号栈检查栈顶和空栈边界，队列展示 BFS 等待顺序和空队列出队，冒泡排序展示相邻比较、交换与已就位的右侧区间。排序复用原回放控制，提供四元素、空数组和单元素案例。[操作说明](courses.md#操作与核对)
- 目录发布六门已核对微课。新微课保存当前场景、轨迹步骤、完成情况和检查作答，旧版记录按零步骤读取。结果和检查答案由各自算法轨迹得出。宽横屏并列显示操作与高亮伪代码。复用现有本机复习安排。
- Windows、JDK 21、SDK 35 和 Gradle 8.10.2 执行 `gradle.bat --offline --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleTrial :app:testTrialUnitTest :app:lintTrial` 成功。Debug 和 Trial 各通过 44 项 JVM 测试，新增 7 项，含对 216 组三元素数组的参考排序对照。两版 Lint 各 0 错误、1 条现有 Kotlin 版本更新提示。
- APK 签名及课程资产校验通过。Trial 保持独立包且无互联网权限，两个变体的合并配置无通知权限，未加入后台任务。Debug SHA-256 为 `8d3a896c942bb6353c346a2258992dfd3c04512880c20fc177c4d468b9a4cd8d`，Trial 为 `d58b13ba4e27e647bcdac5e1a96a326079423c9a5479a60615977fcab65df283`。
- 真机 V2352A 的 ADB 已连接，首轮系统安装在锁屏状态下等待超时，解锁后继续验收。[真机操作步骤](android-verification.md#栈队列与冒泡排序验收)
- 手机解锁后，覆盖安装并核对新版 Trial APK 的 SHA-256。无本地服务转发时，在模拟 320 dp 竖屏完成栈、队列两个微课，核对错误操作提示、空栈、空队列和检查题。队列停在 B、C 等待时强制结束进程，随后从继续学习恢复，实际出队顺序为 `A → B → C → D`。完成冒泡排序的单步比较、交换、回退和复位。
- 横屏运行冒泡排序，暂停在第 4/16 步，确认停留后继续播放至 `[1,2,2,4]`。核对终止帧高亮第 6 行。空数组及单元素均无比较，检查题通过。验收结束后恢复原设备分辨率和旋转模式。
- 三门内置样例答对后均出现在「今日复习」的后续安排中。
- 插入排序、归并排序及快速排序分区属于第二批。

## 20 · 插入、归并与快速分区（续开发第三阶段第二批）

- 在 `351b290` 上新增三个独立的轨迹。插入排序显示 key、空位和有序前缀，归并排序显示半开子区间和左右读取位置，快速排序微课显示末元素基准及一轮分区的扫描边界。每课可在比较时点选操作，也可单步、回退、暂停、重置和拖动回放进度。常规和空数组场景完成后开放理解检查，可选做单元素。[课程操作](courses.md#操作与核对)
- 目录现发布九门已核对的离线微课。新课沿用轨迹步、本机答题记录和复习队列，无需迁移已有作答。左右归并头相等时先取左侧，插入排序相等时停止右移，分区严格按小于基准划分左侧。
- Windows、JDK 21、SDK 35 和 Gradle 8.10.2 执行 `gradle.bat --offline --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleTrial :app:testTrialUnitTest :app:lintTrial` 两次成功。Debug 与 Trial 各通过 51 项 JVM 测试，新增 7 项，包含 781 组小数组的插入及归并结果对照和 780 组非空数组的分区不变量检查。两版 Lint 均为 0 错误、1 条现有 Kotlin 版本更新提示。
- 两个 APK 通过签名检查，课程资产与源码一致。合并清单核对 Trial 仍是独立包、无互联网权限，两版均无通知权限与 WorkManager 组件。Debug SHA-256 为 `2734ae46bb407ce568f5860d871a974555801bc90b02530592239c35189f84be`，Trial 为 `f03032e87a6c4c809c1d1a164a16baf5da1338ca56a919851e6aef6737f799af`。
- 在 V2352A（Android 16）覆盖安装新版 Trial，并核对安装包散列。没有设置本地服务转发。在模拟 320 dp 竖屏下，插入排序通过错误操作拦截、单步、回退、重置、播放暂停、强制停止后续学、空数组和检查题。归并课实测两侧同为 1 时，拒绝先取右侧，接受先取左侧。正常合并、空数组和检查题通过。
- 快速分区的错误选择保持在原步，相等元素留在右区。横屏实测伪代码与操作并排，常规例的基准下标为 2，空数组没有基准，单元素基准下标为 0。检查题通过。[真机复验步骤](android-verification.md#插入归并与快速分区验收)
- 三门新课答对后均出现在后续复习安排。真机验收使用内置样例，结束后恢复设备分辨率与旋转模式。

## 21 · DFS 与二叉树遍历（续开发第四阶段）

- 在 `9110fe0` 上新增 DFS 递归栈和二叉树三种遍历两门离线微课，目录共十一门。DFS 显示节点入栈、跳过和返回；树遍历在同一棵树上切换前序、中序、后序。两课分别显示递归栈和访问次序，同值节点按字母标识独立访问。回放、续学和检查题复用本机课程记录。[课程操作](courses.md#操作与核对)
- 新微课使用适应宽度的固定节点布局，支持点图或点按钮。窄竖屏的场景按钮可换行，宽横屏在操作旁显示伪代码。图与路径组继续提供原有 BFS 和 Dijkstra 实验入口。
- Windows、JDK 21、SDK 35 和 Gradle 8.10.2 离线完成 Debug 与 Trial 的构建、JVM 测试及 Lint。两版各通过 59 项测试，其中新增 8 项。DFS 覆盖空图、单节点、有环图、重复值及非连通图；三种树遍历分别覆盖空树、单节点、多节点和相等值，并核对代码行映射与检查题开放条件。两版 Lint 各 0 错误、1 条现有 Kotlin 版本更新提示。
- 两个 APK 的签名和内置课程文件通过校验。Trial 为独立包且无互联网权限，两版均无通知权限与 WorkManager 组件。Debug SHA-256 为 `f7974f4105138ef6dd3648ac74a224af01f0723f890d8048edd969dcd23dbbcb`，Trial 为 `6acf606a656afd4803111bfb07b32fbe9c630c8a3fa0e45890cea0adf62dc9a6`。
- 在 V2352A（Android 16）覆盖安装 Trial 并核对散列，验收时未设置 ADB 服务转发。模拟 320 dp 竖屏下，实测 DFS 错选 C 留在原步，点图中 B 后递归栈为 `A → B`，其触控区域实测为 48 dp × 48 dp。强制结束进程后续学恢复到原步。D 出栈回到 B，最终访问次序、空图、单节点与检查题均通过。[真机复验步骤](android-verification.md#dfs-与二叉树遍历验收)
- 树微课在模拟 320 dp 竖屏显示五个场景入口。前序进入 A 后，点 B 保持第 2 步并在图上方显示提示，点 A 到第 3 步并记录访问。前序、中序和后序实测分别为 `A → B → D → E → C`、`D → B → E → A → C`、`D → E → B → C → A`。切到原生分辨率的横屏时，后序保留第 2 步，轨迹与伪代码同屏分栏。
- 空树、单节点和检查题通过真机验收，两课答对后均出现在「今日复习」的后续安排。验收结束后恢复手机尺寸和旋转设置。

## 22 · 复习提醒与待学桌面小组件（续开发第五阶段）

- 在 `d6c509f` 上增加今日复习中的提醒开关、暂停到明天、恢复和关闭入口。用户主动开启后才请求 Android 13 及以上的通知权限。通知只提示到期复习，点按进入本机队列。每天 9 点后检查，最多发送一次。
- 待学小组件显示到期数量或空状态，支持从今日复习申请添加，也可在启动器组件列表中添加。作答、自评和清除记录后重新计算小组件内容。现有学习进度与复习数据继续由同一份本机存储提供。
- 平台 `JobScheduler` 只在有复习计划且提醒可用或已放置组件时保留周期任务。两版清单声明 `POST_NOTIFICATIONS` 与用于任务跨重启恢复的 `RECEIVE_BOOT_COMPLETED`，`JobService` 由系统绑定。Trial 保持无互联网权限，两版均无需精确闹钟权限或 WorkManager。
- Windows、JDK 21、SDK 35 和 Gradle 8.10.2 下，`gradle.bat --offline --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleTrial :app:testTrialUnitTest :app:lintTrial` 成功。两版各通过 62 项 JVM 测试，其中新增 3 项覆盖默认关闭、9 点时窗、暂停恢复、空队列和单日去重。Lint 各 0 错误、1 条已有 Kotlin 版本提示。
- 两版已通过签名、合并清单和内置课程资产校验。Debug SHA-256 为 `7c03dd38004571b77c380cf9adf8e83eb31471060092a2bf37522bce94d04570`，Trial 为 `d3feda747e866600bf1d6c6ae95f030410977ba909c84031f866c00b01763bd0`。[真机复验步骤](android-verification.md#复习提醒与待学小组件验收)
- 在 V2352A（Android 16）覆盖安装两版并分别比对 APK 散列。真机没有本地服务转发。Debug 的隔离用例确认默认关闭、仅主动开启时出现权限询问、拒绝后仍可访问到期题。授权后投递通知，暂停后撤下通知及阻止投递，手动恢复后同日不重复发送。
- 应用退到桌面后，使用 `adb shell cmd jobscheduler run -f com.algorithmmirror 6101` 触发已排程的后台任务，通知显示通用提示并可点开今日复习。在同一手机的标准 Android `AppWidgetHost` 中绑定 Debug 组件，实测 1 项到期、点按直达对应安装包、清除后显示空态。清除同时移除当前通知与后台任务，随后逐字节恢复 Debug 测试前的学习数据。
- 移除临时测试宿主后，继续核对手动关闭提醒会撤销后台任务，冷启动后仍为关闭，随后再次恢复 Debug 原有学习数据。vivo 原生桌面的放置未实测成功，组件渲染、刷新与跳转以标准 Android 测试宿主的结果为准。跨重启恢复使用系统持久任务，本轮验收没有重启手机。

## 23 · 分享导入与图片 OCR 评估（续开发第六阶段）

- 在 `912b842` 上增加纯文本和链接分享接收。分享进入可编辑预览，确认后才保存为本机题面。保留换行、代码缩进和链接原文。每包保存一份题面，已有题面时确认替换，首页可回看、编辑或清除。空输入和超长文本会显示提示。[操作说明](courses.md#分享导入与本机题面)
- 两版均通过合并清单检查。分享接收仅声明 `ACTION_SEND` 的 `text/plain` 和 `text/uri-list`，内部编辑 Activity 禁止导出。两版未增加权限，Trial 无互联网权限。链接保持为本机文本，分享入口不启动浏览器或读取文件。
- Windows、JDK 21、SDK 35 和 Gradle 8.10.2 运行 `gradle.bat --offline --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleTrial :app:testTrialUnitTest :app:lintTrial` 成功。两版各通过 66 项 JVM 测试，新增 4 项覆盖文字与缩进、剪贴条目和链接、输入作用域及长度上限。两版 Lint 各 0 错误、1 条已有 Kotlin 版本提示。
- APK 签名和内置课程资产校验通过。Debug SHA-256 为 `e243caf85ea14c03a420586d441aae184a796fc8736468bb694f83ee2bbee6b8`，Trial 为 `d976a8cb91b48c14701057a6c25c7abc9744c36f337122c68c43393e4c63c199`。
- 评估对比系统照片选择器、内置中文 OCR、按需下载模型和已做基础接口验证的云端 OCR，列出代码、公式与低质量图片的验收样例。本阶段未集成识别引擎或上传图片。[图片 OCR 评估](ocr-evaluation.md)
- 在 V2352A（Android 16）覆盖安装 Debug 与 Trial，核对安装散列，验收未设置本地服务转发。`adb shell cmd package query-activities` 核对两个包都接收两种文字 MIME，图片 MIME 不列出两个包。使用 `adb shell am start -a android.intent.action.SEND` 注入合成题面和链接，实测 Trial 的缩进、预览取消、编辑旋转、确认、冷启动恢复、替换确认、空输入、超长输入和清除。Debug 实测链接原样保留、记录与 Trial 隔离。测试题面已清除，设备旋转设置已恢复。[真机验收步骤](android-verification.md#文字与链接分享导入验收)
