# 开发阶段记录

本页保留项目里程碑和可追溯证据摘要，避免重复操作手册与测试细节。阶段功能以源码为准，复验步骤见[Android 验收指南](android-verification.md)、[课程操作说明](courses.md)、[工程验收](engineering-acceptance.md)和[C++ 验证说明](cpp-verification.md)。完整变更可从 Git 提交历史追溯。

## 2026-12-23 · 阶段 B 全课程个性化练习

- `practiceVariant` 覆盖全部 20 类课程交互：每类至少两种固定 seed 的可复现变式，一半偏数值预测，一半偏边界 / 迁移选择。答案直接由本地轨迹函数（`lowerBound`、`rangeSum`、`applyUpdates`、`heapTrace`、`windowTrace`、`knapsackBest` 等）计算，未调用模型。
- 错因键由 8 类扩到 18 类，新增半开区间哨兵、指针保存、路径目标、栈顶、队列顺序、排序步骤、遍历顺序、窗口收缩、子问题转移和差分还原。换题练习答错写入对应错因，答对计入纠正；推荐理由改为先做换题练习再回看，并把复习中已掌握的课程排除在推荐之外。
- `CourseAttempt` 新增 `practiceSeed` / `practiceSolved` 并由 `LearningStore` 持久化；旧记录缺省为 0，课程内容版本升级后随记录一起失效。技能面板显示「已答对 N 道换题练习」，错答可重试，答对后进入下一条变式。
- `PracticeTest` 增至 6 项：20 类课程都有 ≥2 种变式、同一 seed 结果稳定、选项唯一、前缀和与差分变式对照独立朴素实现、练习状态越界收敛。JVM 117 项通过，Python 67 项（11 跳过）通过，Lint 各 0 错误、1 条既有 Kotlin 版本提示，`verify_mobile.py` 通过 20 门课程资产校验。
- 正式 Debug SHA-256 `360cbc679c08703f11c73909728d51936623b2ace61ebd1979f36b0663da572a`（10,202,596 字节），Trial `cd9f39a738e557d96bd1aa738c826b09a54f9fc62e70d2785e87b24d6f32bbeb`（7,309,238 字节）。阶段 B 的设备检查与阶段 C 合并执行。

## 2026-12-23 · 阶段 A 前缀和与差分数组微课

- 课程包由 18 门增至 20 门，新增「前缀和与区间查询」「差分数组与区间更新」，并新建「区间处理」分组。两课使用 `PrefixTrace` / `DifferenceTrace` 单份确定性轨迹同时驱动数组单元格、步骤文字与伪代码行。
- 前缀和覆盖半开区间、`prefix[0] = 0` 哨兵、空区间、全区间、单元素、负数与重复查询；差分覆盖 `r = n` 哨兵、负增量、重叠更新、单元素与空更新。主例和必做场景走完后开放检查，错答有专门提示且可改选。
- 新增 `prefixSums` / `rangeSum` / `differences` / `applyUpdates` / `restore` 独立实现作对照。JVM 侧 `PrefixSumCourseTest`（8 项）与 `DifferenceArrayCourseTest`（7 项）覆盖逐场景对照与 n ≤ 4 的穷举边界，Python `test_range_courses.py` 再独立穷举一次。
- `Cells` 单元格补「下标 x，值 v」语义，读屏聚焦单节点；新增课程复用既有 180 ms 动效与窄屏布局。
- 正式 Debug / Trial 各 113 项 JVM 测试通过，Lint 各 0 错误、1 条既有 Kotlin 版本提示；Python 67 项（11 跳过）通过；`verify_mobile.py` 通过 20 门课程资产校验。
- 正式 Debug SHA-256 `1bc2822549ecc5ffd9abab6b30cdb40a9006b7b4f1b24ac8b9b818495adad6c9`（9,997,537 字节），Trial `955b7a9dc2cfe2c417225fa45c4362b4a42186ee8341f5e4d530d1860ba78f49`（7,292,854 字节）。
- 隔离包 `com.algorithmmirror.verify` 在 V2352A / Android 16 复验前缀和主例预测、差分边界与还原、`r = n` 哨兵提示、1.5 倍字体与横屏；检查题判分由 JVM 测试覆盖，TalkBack 人工听读未开展。

## 早期工程基线

- Android 二分查找轨迹、代码联动、边界案例、学习记录和匿名离线 Trial 版。
- Windows MSVC 本机 C++ 编译/运行、反例搜索与重放；服务端健康检查和规则诊断；可选模型候选及模拟面试追问。
- 链表反转、BFS/Dijkstra、竞赛专项训练、断点续学和比赛演示材料。
- 详细事实、失败复验和早期 APK 散列由 Git 历史保存；操作及验收入口列于上方文档。

## 六阶段移动学习扩展

| 阶段 | 主要提交 | 交付摘要 |
| --- | --- | --- |
| 1 · 课程目录和微课 | `937be41` | 三门离线微课、继续学习/今日练习、版本化课程内容和本机进度。 |
| 2 · 复习和快捷方式 | `0e84c13` | 本机复习队列、自评间隔规则、建议开关、继续学习和今日复习快捷方式。 |
| 3 · 算法微课 | `19291e1`、`9110fe0` | 栈、队列、冒泡、插入、归并和快速分区，共九门课程。 |
| 4 · DFS 和树 | `d6c509f` | DFS 递归栈、二叉树遍历与可操作轨迹。 |
| 5 · 通知和组件 | `912b842` | 用户主动开启的复习通知、平台任务和待学小组件。 |
| 6 · 分享导入和 OCR 评估 | `ecb825e` | 分享纯文本/链接，经预览编辑和用户确认后保存；另完成 OCR 方案评估，未集成 OCR。 |

## 最近一轮验证记录

- Debug、Trial 使用 Windows、JDK 21、SDK 35、Gradle 8.10.2 执行 `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleTrial :app:testTrialUnitTest :app:lintTrial`，记录为构建成功，两个变体各 66 项 JVM 测试通过。Lint 各 0 错误、1 条 Kotlin 版本更新提示。
- 两个 APK 的签名及课程资产校验通过。Debug SHA-256：`e243caf85ea14c03a420586d441aae184a796fc8736468bb694f83ee2bbee6b8`；Trial SHA-256：`d976a8cb91b48c14701057a6c25c7abc9744c36f337122c68c43393e4c63c199`。
- 记录了 V2352A（Android 16）课程、复习、通知、分享等真机验收。小组件使用标准 Android `AppWidgetHost` 验收；vivo 原生桌面的实际放置未验证成功。学生试用效果没有数据。
- 当前工作区保存的 Debug/Trial 测试 XML 分别汇总为 66 项通过、0 失败。APK 当前散列与上述记录一致。本次再次构建因 Gradle Wrapper 无权创建用户 Gradle 目录中的锁文件而未能启动；本轮核对未冒充为重新构建。

## 2026-12-19 · 移动端学习样板与最小堆

- 在六阶段工作区上增补第 12 门课。共用主题、可换行回放控件、折叠伪代码、课程进度与复习。独立快照记录每步数组、比较下标、暂时违反堆序的边和伪代码行。取出后选较小孩子，同值选左，父子相等停止。复用原 Dijkstra 入口和算法。
- 默认 SDK 缺少 android-35，Wrapper 在沙箱内无法写入锁文件。使用可写 Gradle 用户目录、JDK 21 与仓库 .local/sdk，按 README 执行两版构建、测试和 Lint。各 69/69，0 失败、错误或跳过。Lint 各 0 错误、1 条 `ReportShortcutUsage` 提示（位于本阶段未修改的快捷方式文件）。两包签名、课程资产和清单核对通过。Python 课包测试用 `python -m unittest discover -s tests -p test_heap_course.py -v` 通过。
- 真机采用临时包名，避免覆盖原有安装。插入 1 后恢复第 2/7 步，取最小值时左右孩子依次试选，检查题从 9 改为 3 后复习日期推迟一天。变式选下标 1，进入图实验并核对权重和目标。重做后再验证清除和冷启动。更新临时包时 ADB 返回 INSTALL_FAILED_ABORTED，随后设备 APK 散列与更新包一致。320 dp、横屏及大字号检查后又调整了数组宽度、分栏与配色。最终修改仅做构建和自动化复验，详见[当前状态](current-status.md)。
- [操作说明](courses.md) · [复验步骤](android-verification.md)

## 2026-12-19 · 移动路线阶段 0 与 1

- 先复跑堆课基线，Debug 和 Trial 各 69/69，Lint 各 0 错误、1 条 GradleDependency。临时包最初和正式包争用 R.jar，改到单独的构建输出目录后成功。V2352A 验证最终布局与学习记录，用户另行确认堆课 TalkBack 听测正常。
- `Connectivity.kt` 使用同一个按大小合并、路径压缩的并查集驱动两课。新增 `ConnectivityDiagram.kt` 和 `ConnectivityExercise.kt`，接入现有课程资产、进度、复习和课间跳转。声明的系统权限、存储位置及网络边界未变。
- `ConnectivityTest.kt` 用分量重新标号对照 6,561 组操作，用 Prim 森林对照 729 张四节点图，检查同权排序、提前停止、错答、恢复和复习等。两版构建和测试通过，各 74/74，Lint 各 0 错误和 1 条 Kotlin 版本提示。两项 Python 课程测试通过，APK 签名、课程文件、包名和网络权限核验通过。
- 真机用隔离 Debug 包，避免覆盖已有两包。并查集第 9/11 步核对 parent[3] 从 2 改为 0，仍有两个集合。Kruskal 第 6/10 步错误接受 1–2 后显示同分量成环原因，改选跳过。断开图结束有两个分量，总权重 3。横屏脚本最初向页顶找重置未命中，改为从上向下滚动后操作通过。数据与证据边界见[当前状态](current-status.md)，[演示步骤](courses.md#两分钟演示)按两分钟设计。下次从路线阶段 2 开始。

## 证据边界

演示和开发者自测不能代替学生试用。通知和桌面组件的设备行为受系统启动器影响。第六阶段图片 OCR 只有评估报告，移动路线阶段 4 才接入。对外材料应明确这些范围，不将计划或评估写成已交付功能。

## 移动路线阶段 2 · 半开区间和拓扑排序

Training.lowerBound 增加观察回调，训练与课内共用同一循环。拓扑排序重放已校验的点边操作。线性扫描和全部合法选择分支对照通过。Debug 与 Trial 各 76/76，Lint 各 0 错误和 1 条版本提示。

## 移动路线阶段 3 · 可解释推荐

Practice.kt 按固定优先级推荐，保留现有排期。新增本地错因计数、展开原理次数、纠正与自评，复习保存上次正误。未采集题面、个人身份或上传记录。Debug、Trial 各 78/78，Lint 各 0 错误和 1 条版本提示。

## 移动路线阶段 4 · 印刷题面与本机校对

引入离线引擎和两种语言的本机模型，来源与校验见 [第三方清单](third-party.md)。Trial 从 7,209,110 增至 39,905,010 字节，Debug 从 10,002,768 增至 42,700,326 字节。两版均通过构建、签名和资产检查，各 80/80，Lint 只有 Kotlin 版本提示。设备识别发现错字和指数丢失，保留逐字校对及纯文字降级，详见 [设备记录](android-verification.md)。

## 移动路线阶段 5 · 开发自测

完成双变体复验、权限与离线资源核对、单机性能采样、[评审材料](mobile-acceptance.md)与匿名试用任务单。新增 tools/verify_mobile.py 复核已构建的 APK 与报告。学生试用人数为 0，未作学习效果推断。验收结束后卸载四个临时包，核对原应用及 Trial 均保留，显示为 1260×2800、字号 1.0、自由旋转。
