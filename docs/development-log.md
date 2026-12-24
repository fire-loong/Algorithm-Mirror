# 开发阶段记录

本页保留项目里程碑和可追溯证据摘要，避免重复操作手册与测试细节。阶段功能以源码为准，复验步骤见[Android 验收指南](android-verification.md)、[课程操作说明](courses.md)、[工程验收](engineering-acceptance.md)和[C++ 验证说明](cpp-verification.md)。完整变更可从 Git 提交历史追溯。

## 2026-12-24 · 切换讯飞 MaaS 新账号模型并发布网关 1.2

- **起因与凭据实测**：旧 MaaS key 调用返回 `11200`（账号无有效订单 / 额度不足）。按仓库外 `maas_models.json` 的新 key 先做真实调用探测：文本模型 `xopdeepseekv4flash0731`、`spark-x2.6-4b`、`spark-x2.6-1.7b` 与视觉模型 `xopdeepseekocr` 可用；`xophunyuanocr`、`xoppaddleocrv16`、`xop3qwen8bembedding`、`xop3qwen8breranker` 与旧 key 在新账号下均为 403（未订购）。`spark-x2.6` / `spark-x2.6-4b` 传 image_url 返回“纯文本模型无法读取图片”，确认视觉只能走 `xopdeepseekocr`。
- **默认模型切换**：`server/model_gateway.py` 的 `CHAT_MODELS` 改为 `(xopdeepseekv4flash0731, spark-x2.6-4b, spark-x2.6-1.7b)`、`OCR_MODELS` 改为 `(xopdeepseekocr,)`，OCR 质量偏好表保留旧顺序并与白名单取交集；`server/model_diagnosis.py` 的 `MAAS_DEFAULT_MODEL`、`server/.env.example`、`docs/diagnosis.md` 同步为 `xopdeepseekv4flash0731`。未跟踪的 `model.json`（600）写入新 key 与新模型目录，星火图像 WSS 独立凭据保留不动。
- **OCR 提示词与参数（实测驱动）**：对两张合成算法题面图做对照，长转写指令会诱发 `xopdeepseekocr` 幻觉扩写，`temperature=0` 长指令下出现整句复读直到 4096 上限；最短指令「识别图片中的文字，只输出原文。」+ `temperature=0` 在两图各 2 次中 4/4 完整命中中文、`10^5`、`<=`、代码缩进与复杂度，延迟约 0.6–1.0s。`max_tokens` 保持 4096（实测 8192 触发 HTTP 500 / code 10012）。
- **网关健壮性**：新增 `_degenerate_ocr()` 按句读 / 换行统计长度 ≥8 的重复片段，同片段出现 ≥5 次判为复读并返回 502 `provider_invalid_response`，避免把循环文本当结果；`explain()` 重构为 `_explain_once()` + 白名单顺序 fallback，主模型返回无效严格 JSON（含多余字段）或 `provider_rejected`（403 类）时自动换两个 spark 备选，429 / 504 / 连接错误不重试，保护 Android 端 12s 读预算；`_json_object()` 在直接解析失败后截取最外层 `{...}` 再试一次，容忍 JSON 外的开场白 / 结束语，严格两键契约与既有 400/502 测试不变。
- **测试**：`python -m pytest tests -q` 89 passed、11 skipped（新增复读检测、OCR 复读拒绝、explain 备选切换、429/超时不重试、JSON 外壳提取共 6 个用例，并给既有 OCR 请求用例补 `temperature=0` 与提示词断言）；`RUN_LIVE_MODEL_TEST=1` 下 `tests/test_model_live.py` 2 passed。本地起真实网关，`/ai/explain` 连续 10 次全部通过严格校验（2.5–4.1s，均命中主模型），`/ai/ocr` 2 次约 0.9s，`/diagnosis?use_model` 为 `source=model`、`model_status=used`。
- **部署 1.2（不影响其他项目）**：打包仓库当前 `server/` + `shared/` + `serve.py` + `Dockerfile`（21 个文件，不含测试与 `.local`），在服务器构建 `algorithm-mirror-gateway:1.2`；部署前快照 `backups/20261224-185842/`（ps、inspect、旧 model.json、旧 gateway.env）。切换时仅 `docker stop/rename/run` 网关容器：旧 1.1 改名为停止态 `am-gateway-rollback-20261224-185842`，新容器沿用 `-p 18080:18080 --restart unless-stopped --env-file ... -v model.json:ro`，健康检查失败自动回滚；1.0 回滚容器、1.0/1.1 镜像、全部备份与其他容器均未改动。
- **公网复测**：`http://39.105.133.59:18080/health` 200；`/diagnosis?use_model` 200 且 `source=model`、`model_status=used`、模型 `xopdeepseekv4flash0731`（约 2.2–2.5s）；公网连续 10 次 `/ai/explain` 全部 200（2.8–4.0s，无 502，全部主模型）；2 次 `/ai/ocr` 约 0.8–1.0s；服务器本机 8080 / 8081 / 8090 / 8720 仍均 200，其他容器镜像与状态前后对比无变化。
- **遗留**：HTTPS 与客户端鉴权 / 配额仍未做（无域名 / 证书；网关目前只有进程级限流）；两个停止的回滚容器暂留观察；OCR 质量结论仅基于两张合成样本；`/ai/image` WSS 通道维持原状。

## 2026-12-24 · 云端网关部署到 39.105.133.59

- **环境勘察**：Alibaba Cloud Linux 3、Python 3.6.8（低于 `dataclasses` / `ThreadingHTTPServer` 所需版本）、systemd 239、无 nginx、Docker 26.1.3；宿主机已有 5 个容器占用 8080 / 8081 / 8090 / 8720，本地已有 `python:3.11-slim` 镜像。
- **部署方式（不影响既有项目）**：在 `.local/deploy` 组装 `server/` + `shared/*.json` + `serve.py`（把监听地址与端口改为环境变量，默认 `0.0.0.0:18080`）+ `Dockerfile`，打包上传到 `/opt/algorithm-mirror-gateway`，构建 `algorithm-mirror-gateway:1.0` 并以容器 `algorithm-mirror-gateway` 运行（`-p 18080:18080 --restart unless-stopped`）。未修改其他容器、端口、nginx 与系统配置；部署前后既有容器 uptime 未变。
- **冒烟结果**：`/health` 返回 200 与 `{"status":"正常","service":"算法镜"}`；未知路径 404；`/diagnosis` 用 `tests/test_health.py` 的示例载荷返回 200 且 `source` 为 `rules`；`/ai/explain` 在无凭据时返回 400 `invalid_fields`，未回退到本地模型。
- **外网放行**：安全组添加 TCP 18080（来源 0.0.0.0/0）后，本机 `curl http://39.105.133.59:18080/health` 返回 200 与 `{"status":"正常","service":"算法镜"}`；只新增端口，未影响 8080 / 8081 / 8090 / 8720 上的既有容器。
- **模型凭据接入**：`model.json` 以 600 权限放 `/opt/algorithm-mirror-gateway/model.json`，只读挂载到容器 `/app/model.json`（`load_config()` 返回 `configured=True`、`image_configured=True`）；另生成 600 的 `gateway.env`（`MODEL_PROVIDER=xfyun-maas`、`MAAS_API_KEY`、`MAAS_MODEL_NAME=spark-x2.6`）供 `/diagnosis` 的 `use_model` 分支使用，密钥不进仓库、不打印。
- **模型实测失败**：`/diagnosis` 的 `model_status` 为 `http_403`；容器内直连 MaaS 得到 `11200 no valid authorization: the account lacks an active order, has insufficient quota, or the order is invalid`。判定为讯飞账号订单 / 额度问题，需要先在控制台订购或充值，再复测 `/ai/*` 与 `use_model`。
- **尚未配置**：HTTPS（无域名与证书）；Trial 包只接受 HTTPS 网关。

## 2026-12-24 · 课程内检查题批量判分（脚本驱动真机触控）

- **范围**：把「逐场景走完 + 实际作答检查题」的脚本扩展到 10 门课，逐课走到必做场景末步后点选选项，直到出现「作答正确 · 微课已完成」。完成课目与选项：前缀和「6」、差分「a[3] = 6，a[4] = 5」、插入排序「右移 4」、归并「左侧的 1」、快速分区「留在基准右侧区域」、DFS「返回到 B」、二叉树遍历「D → B → E → A → C」、滑动窗口「3」、0-1 背包「7」、单调栈「5、−1、4、−1、−1」。连同冒泡、KMP、Trie，共 13 门课完成整课判分。
- **驱动层修正**：场景 chip 改为精确匹配（原先会命中题干里的同名文字）；已选中的 chip 再点不触发重置，补充点一次「重置」回到第 1 步；检查题选项改为在「理解检查」标题下方查找，避免把轨迹气泡里的同名数字当成选项。三点都是脚本问题，未在应用中发现新缺陷。
- **设备掉线**：第二组重试（零钱兑换等五课）开始后无线 adb 断开，`adb devices` 为空、`adb mdns services` 无记录、`adb connect` 无法解析主机，本轮验证就此停止。掉线前确认设置仍为无 `wm size` 覆盖、字体 1.0、自动旋转 1、动画三项 1、TalkBack 未启用。
- **未验**：零钱兑换 / 区间调度 / 回溯子集 / LCS / 单调队列五课判分（场景未走完、门控未开），栈、队列、链表、路径目标、二分边界、lower_bound、拓扑排序、并查集、Kruskal、最小堆十课判分，TalkBack 人工听读，真实学生试用（0 人）。

## 2026-12-24 · 阶段 L 补测续：课程内检查题判分与逐课抽查

- **三课整课判分（真机实际触控）**：冒泡排序（四元素 16/16、空数组 2/2）、KMP（主例 18/18、无匹配 10/10、重叠匹配 11/11）、Trie（主例 34/34、词是前缀 29/29、缺失路径 20/20）走到必做场景末步后门控消失；三课均先选错项（「下标 0」「0,4」「true / true」显示「已选 · …」与「还需核对」），再改选正确项得到「作答正确 · 微课已完成」。冒泡课后目录计数变为「已完成 1 / 28 门微课」。
- **KMP 依据与计数**：完成后显示「命中起点 0 后 j 回退到 pi[3] = 2，因此 2 和 4 也能命中；起点 6 剩余字符不足，不再命中。」，技能面板显示「理解检查答错 1 次 · 纠正 1 次」。
- **持久化与复习**：`run-as` 读到的 `explored` / `answer` 与界面一致（`bubble-pass` = `small, empty` / `3`；`kmp-string-match` = `single, none, overlap, sample` / `0,2,4`；`trie-prefix-tree` = `sample, prefixWord, missing` / `false / true`），三课 `evidence.CHECK` 为 1，`review.records` 写入次日 `due_day`。
- **逐课抽查**：单调栈、零钱兑换、0-1 背包、区间调度、DFS 各点 2 次「下一步」后步数由 1 推进到 3；并查集无轨迹回放但显示「第 1/11 步」与父指针，拓扑排序显示零入度队列与入度表。
- **驱动脚本时序**：课程页刚打开即点场景有一次未生效（应用记录里该场景未被标记 `explored`），重试后正常进入 1/18 并走完；结论按「脚本时序问题」记录，未记为应用缺陷。
- **设备收尾**：`wm size` 无覆盖、字体 1.0、自动旋转 1、三项动画缩放 1、TalkBack 未启用；未卸载应用。
- **未验**：其余课程的完整走步与判分、TalkBack 人工听读、真实学生试用（0 人）。

## 2026-12-24 · 阶段 L 补测：安装自动化与路径直达修复

- **安装摩擦**：扩展 `tools/install_apk.py`，自动点击 vivo 的「重新安装」「继续安装」并勾选风险确认复选框，adb 路径按 `ANDROID_HOME` / `.local/sdk` / PATH 解析，安装后恢复 `verifier_verify_adb_installs`，卡在「正在安装」时重试一次。同版本重装与卸载后重装均由脚本完成。
- **真机发现的缺陷**：今日路径的「继续练习 / 错因」任务点击后停在课程顶部，未按 `pathEntry` 直接进入步骤练习。`MainActivity.openPathTask` 改用 `pathEntry`；`CourseLessonScreen` 新增 `focusPractice` / `onFocusHandled`，在技能面板 `onGloballyPositioned` 取得偏移后滚动，`LearningPage` 支持外部 `ScrollState`。复测点击任务直接停在「技能 · 闭区间边界 / 步骤练习 · 1 / 9」。
- **路径语义复测**：二分查找标「没掌握」后排第一并显示对应理由；改「继续练习」后理由与顺序保持。
- **跨日重建**：用 `run-as` 把 Trie 复习记录的 `due_day` 改为前一日并重启，首页「到期复习 · 1 项」、路径第一条为 Trie 到期复习。
- **复习判分**：答错显示解释与「本次答错，安排明天再复习。」，评「仍不熟」后「已记录，下次复习 2026-12-25。」并清空到期队列。
- **课程抽查**：栈、队列、冒泡、链表、树、最小堆、并查集、0-1 背包、LCS 的步骤练习首帧、伪代码与回退/重置按钮正常；此前已测 Trie、KMP、单调队列、二分查找。
- **验证**：Debug / Trial 各 208 项 JVM 测试、Lint 各 0 错误 1 条既有提示、`verify_mobile.py` 通过 28 门课程审计；Debug SHA-256 `8794ab09…9d7b4706`（11,018,919 字节），Trial `a7b34b2f…d041b46b`（7,476,682 字节）。
- **未验**：KMP / Trie 剩余场景与课程内检查题完整判分、其余课程完整走步、TalkBack 人工听读。

## 2026-12-24 · 阶段 L 真机验收与 KMP 预测按钮修复

- **设备接通**：vivo V2352A / Android 16（1260×2800，560 dpi ≈ 360 dp）经无线 adb 安装正式 Debug 包。
- **已验**：首页 28 门与目录计数；今日路径暂停 / 恢复 / 跳过（0/3 → 1/3 并标「已跳过」）；Trie 课页先修与动手演练；Trie 轨迹回放 34 步的错答不推进、正确推进、上一步回退、离开重进恢复第 2 步；技能面板结构化视觉与步骤练习 1/34 → 2/34、错答计数、纠正计数、进入下一步 / 上一步 / 重置、强停后恢复；KMP 课 1/18 与 `pi` 表；单调队列课 1/23 与理解检查；320 dp（`wm size 1120x2400`）、1.5 倍字体、横屏、三项动画缩放为 0 的可用性；TalkBack 语义树与焦点框。
- **真机发现并修复**：KMP 课在 `j = 0` 时两个预测按钮都显示 `pi[1] = 0`。`KmpExercise.kt` 改为错误项 `pi[1] = 1` 并补对应错因文案；重装后复测按钮可区分，错答有解释且不推进，答对推进到 2/18。
- **持久化旁证**：`run-as` 读取 `learning_records.xml`，`trie-prefix-tree` 写入 `trace_step`、`practice_step` 与错答 / 纠正计数。
- **安装摩擦**：vivo 安装器需先在「已安装相同版本」点重新安装；卸载重装停在「正在安装」时，需在「安全守护」页勾选「已了解应用的风险检测结果」再点「继续安装」。安装期间临时关闭 adb 安装校验，结束后已恢复；卸载重装清空了该包学习记录。
- **设备恢复**：字体 1.0、自动旋转开启、动画三项为 1、TalkBack 关闭、`wm size` 复位。
- **验证**：`testDebugUnitTest` / `testTrialUnitTest` BUILD SUCCESSFUL；`python -m pytest tests -q` 83 passed、11 skipped、83 subtests passed。
- **未验**：其余课程逐类触控与场景、检查题判分、今日路径「没掌握 / 继续练习」排序与直达、跨日重建、TalkBack 人工听读；真实学生试用仍为 0 人。

## 2026-12-23 · 阶段 L–N Trie 前缀树微课

- **阶段 L（2026-12-23）未能执行**：当日 `adb devices` 无连接设备，27 类视觉、今日路径、单调队列与 KMP 课的设备验收顺延；2026-12-24 已在 V2352A 补测，结果见本篇首条。
- **阶段 N**：新增 `TrieCourse.kt`，用一条 `trieTrace` 完成插入与查询：插入复用已有边或新建节点并写终止标记；`search` 走完整条路径后读取终止标记，`startsWith` 走通即 true；缺边立即 false。覆盖共享前缀、词是另一个词的前缀、重复插入、共享前缀分支、缺失路径、单字符与空字符串定义（空串不插入，`search("")` 为 false，`startsWith("")` 为 true）。
- **阶段 N 交互**：课程页 `TrieExercise` 用按钮逐步完成插入、精确查找与前缀查询，错答解释后可重试；`StepPractice` 新增 `triePractice`，两种固定 seed 变体分别覆盖共享前缀分支和「词是前缀」；错因新增 `TRIE`，检查题、先修 `tree-orders` + `kmp-string-match`、复习与今日路径接入。
- **阶段 N 视觉**：Trie 节点按深度分层展示，字符为标签、单词结尾标「词」、当前路径高亮；路径与已走字符复用 `ArrayVisual`，窄屏可换行 / 横向滚动，所有操作有按钮替代。
- **独立对照**：JVM 用朴素集合对全部场景及 0–3 个词、词长 0–2 的组合穷举校验 `search` / `startsWith`，并校验节点 id / parent / depth、终止标记与共享前缀复用；Python `test_trie_course.py` 再独立实现一次集合并核对资产与先修无环。
- **验证（本轮实际执行）**：Debug / Trial 各 208 项 JVM 测试通过；Python 92 项（11 跳过）；Lint 各 0 错误、1 条既有 Kotlin 版本提示；双 APK 构建成功；`verify_mobile.py` 通过 28 门课程资产与包审计。Debug SHA-256 `7a791d81846c2b187c290bb33213196e056c8aa5bc718fd795ceee24c9be091f`（10,440,135 字节），Trial `ade6b44e124e95754a98006c0e4aa5c0a994b38efa813ede1fcb51edb49298b6`（7,476,682 字节）。

## 2026-12-23 · 阶段 L–M KMP 字符串匹配微课

- **阶段 L 未执行**：`adb devices` 仅返回设备列表标题，无连接设备；26 类步骤视觉、今日路径、单调队列课的真机触控与窄屏 / 大字号 / 横竖屏 / 移除动画 / TalkBack 均待验，未记录设备通过。
- **阶段 M**：新增 `KmpCourse.kt`，用一条 `kmpTrace` 同时生成前缀函数构建与文本搜索，帧携带 `text / pattern / pi / i / j / matches`，并驱动步骤题目、答案、伪代码行（`kmpCode`）和视觉。失配只回退 `j = pi[j-1]`，文本 `i` 不后退；命中后 `j = pi[j-1]` 以发现重叠匹配。边界定义为空文本、空模式、模式长于文本都返回无匹配。
- **阶段 M 交互**：课程页 `KmpExercise` 提供逐步预测与错答解释；`StepPractice` 新增 `kmpPractice`，两种固定 seed 变体分别覆盖重叠命中与连续回退；错因新增 `KMP`，检查题、先修 `sliding-window-distinct` + `prefix-range-sum` 与复习 / 今日路径通用逻辑接入。
- **阶段 M 视觉**：`PracticeVisual` 新增 `TextAlignVisual`（文本下标行、按 `i − j` 对齐的模式行、当前比较与命中高亮），并复用 `ArrayVisual` 展示 `pi` 与命中数组；整体横向滚动，窄屏可定位当前比较。
- **独立对照**：JVM 测试用独立朴素匹配对照全部场景并对 0–4 长度文本 / 0–3 长度模式穷举，同时用独立前缀函数参考核对 `pi`、检查 `i` 不回退、连续回退与重叠匹配；Python `test_kmp_course.py` 再独立实现一次朴素匹配并核对资产与先修无环。
- **验证（本轮实际执行）**：Debug / Trial 各 200 项 JVM 测试通过；Python 87 项（11 跳过）；Lint 各 0 错误、1 条既有 Kotlin 版本提示；双 APK 构建成功；`verify_mobile.py` 通过 27 门课程资产与包审计。Debug SHA-256 `d26c643c55b448f7f5f69af2f874fe4ca4118527cf73c4cbe20a1119e45d9f90`（10,425,053 字节），Trial `2797e9cc8a3ccc4961d6b68e19e8ecd94ecd11ff6383d9e3c663d6c2ff99708a`（7,459,790 字节）。

## 2026-12-23 · 阶段 J–L 结构化步骤视觉与单调队列微课

- **阶段 J**：新增 `PracticeVisual`（数组、链表、栈、队列、堆、图、并查集、树、二维 dp 表、组合）与 `practiceVisual(kind, seed, index)`；`SkillPanel` 不再把 `PracticeStep.lines` 直接当正文，而是渲染对应结构。26 类交互每一步都有视觉，步骤数与视觉数由同一轨迹保证一致（`PracticeVisualTest` 对 4 个固定 seed 全量校验）。题目、答案、伪代码行、高亮与状态转移仍来自同一条 trace；错答定位与重试、上一步、重置、`practiceStep` 持久化沿用。
- **阶段 J 可用性**：`PracticeVisuals.kt` 为每个结构补读屏描述；布局使用 `FlowRow` / 横向滚动适配大字号；`MirrorTheme` 新增 `LocalReduceMotion`，读取系统 `ANIMATOR_DURATION_SCALE`，为 0 时 `motionColor` 时长为 0，移除动画不做装饰性过渡。
- **阶段 K**：新增 `MonotonicDequeCourse.kt`、`MonotonicDequeExercise.kt` 与课程资产 `sliding-window-maximum`。双端队列保存下标、队尾在 `a[back] <= a[right]` 时弹出、队头过期才弹出；覆盖主例、窗口等于数组、重复值、负数与空数组；检查题、错因 `DEQUE`、技能与两类固定 seed 变式接入。先修连接 `sliding-window-distinct` 与 `next-greater-monotonic-stack`，课程包 26 门、26 类交互。
- **独立对照**：JVM `MonotonicDequeCourseTest` 用逐窗口暴力最大值对照全部场景与 0–4 长度小规模穷举，并校验队列值严格递减、队头在窗口内、EMIT 与结果前缀一致；Python `test_monotonic_deque_course.py` 再独立实现一次暴力对照与先修环检测。
- **验证（本轮实际执行）**：Debug / Trial 各 192 项 JVM 测试通过；Python 83 项（11 跳过）；Lint 各 0 错误、1 条既有 Kotlin 版本提示；`assembleDebug` / `assembleTrial` 成功；`verify_mobile.py` 通过 26 门课程资产与包审计。Debug SHA-256 `1cc961751867de9eb3d1b6d2ba035ad94fc60e373a8407aed290f903a3efcf7a`（10,413,500 字节），Trial `0c4758beb60250ca2164cdb725d9f26cf537092e46e601747d4af2b96b35db48`（7,442,898 字节）。
- **阶段 L 未执行**：`adb devices` 无连接设备，26 类步骤视觉、今日路径和单调队列课的真机操作、窄屏、大字号、横竖屏、移除动画与 TalkBack 均待验；未写入设备通过结论。

## 2026-12-23 · 阶段 G–I 全量步骤练习、路径语义与回溯 / LCS 新课

- **阶段 G**：`stepPractice` 补齐剩余 14 类交互，现 25 类全部由确定性轨迹生成「预测下一步」练习，每类两种固定 seed 变式。第一批为链表后继、括号栈、FIFO 队列、冒泡 / 插入 / 归并 / 快速分区；第二批为 BFS / Dijkstra 目标、DFS、树遍历、Kruskal、lower_bound、滑动窗口、0-1 背包。问题、结构状态、伪代码行与错因读取同一轨迹；错答可重选，支持上一步、继续、重置与 `practiceStep` 持久化恢复；静态 `practiceVariant` 保留回退。
- **阶段 H**：今日路径顺序明确为「到期复习 → 手动没掌握 → 未解决错因 → 手动继续练习 → 已开始未完成 → 先修就绪新课」，手动状态与错因同样受先修阻塞约束。新增 `finishedCount` 让顶部进度同时计入已完成与已跳过；暂停时 `next` 返回空、任务不可打开且不能跳过，恢复后按原顺序继续；`pathEntry` 统一入口路由：到期复习进复习页，错因与手动继续练习直达步骤练习面板（置顶显示），其余进课程主例，自由选课不变。
- **阶段 I**：覆盖分析后新增「回溯枚举所有子集」（树与递归，先修 `tree-orders`）与「最长公共子序列的二维转移」（动态规划，先修 `zero-one-knapsack`、`coin-change-dp`）。候选对比：KMP / Trie 与现有课程衔接弱、窄屏表格或树布局成本高；单调队列与单调栈重叠；回溯补齐搜索状态树缺口且选 / 不选点按适合竖屏，LCS 把既有一维 DP 扩展到二维表并复用表格组件。两课均有确定性轨迹、步骤预测、空输入 / 无公共字符等边界、检查题、新错因 `BACKTRACK` / `LCS`、两种固定 seed 变式，以及位掩码子集枚举、记忆化递归 + Python 滚动数组两套独立对照。
- **验证**：正式 Debug / Trial 各 178 项 JVM 测试通过（新增 `RemainingStepPracticeTest` 15 项、`TodayPathTest` 6 项、`BacktrackingDpCourseTest` 5 项），Python 79 项（11 跳过，新增 `test_backtracking_dp_courses.py` 4 项），Lint 各 0 错误、1 条既有 Kotlin 版本提示，`verify_mobile.py` 通过 25 门课程资产与 APK 审计。Debug SHA-256 `d845c0f16dd605001549e68a05610090a12f211ab0e80ccf0c1097de651ebb09`（10,375,846 字节），Trial `94f2fab25379a4cdfb8f3a1d5fdc59feb22ccd07d3f4fa98a5599f26a36a5ee9`（7,393,342 字节）。
- **设备未验**：真机不可用，阶段 G–I 的步骤面板、路径交互与两门新课的窄屏、大字号、横屏、TalkBack 及触控流程均待验；未写入任何设备通过结论。

## 2026-12-23 · 阶段 F 区间贪心与步骤练习扩展

- 覆盖分析：当时的 22 门课已覆盖查找、链表、图、栈队列、排序、树、堆、并查集、最小生成树、区间处理、窗口、拓扑、背包、单调栈、零钱兑换，缺口集中在贪心、字符串匹配、Trie、回溯和二维 DP。选择「区间调度的贪心选择」：时间轴可视化清楚、1–2 分钟可完成、与排序和区间处理衔接；未选 KMP（文本表格在窄屏价值低）、Trie（树布局实现成本高）、N 皇后（点按网格与判分成本高）、LIS（与现有两门 DP 课重叠）。
- 新增 `GreedyCourse.kt`、`GreedyExercise.kt` 和课程资产 `greedy-interval-scheduling`：按结束时间排序后逐个判断区间能否接上，覆盖端点相接、单区间、全部重叠和空列表；检查题、错因、技能与练习分支同步接入。课程包 23 门、23 类交互。
- 步骤练习从 6 类扩到 9 类，新增区间贪心、前缀和、差分数组，仍为每类两种固定 seed 变式，全部读取现有轨迹。
- 验证：正式 Debug / Trial 各 152 项 JVM 测试通过（新增 `GreedyCourseTest` 7 项、`StepPracticeTest` 8 项），Python 75 项（11 跳过，新增区间穷举与先修图校验），Lint 各 0 错误、1 条既有 Kotlin 版本提示，`verify_mobile.py` 通过 23 门课程资产。Debug SHA-256 `7a917cc7530de9e4e5735085a2e065660344f90c90be6100c89d8588248129b9`（10,097,273 字节），Trial `aebd2c19e92ebfc49499723cdcdb46e446c891b2301c130eb2ef6cc559c1cb3b`（7,359,606 字节）。
- 设备未验：区间贪心的 320 dp、1.5 倍字体、横竖屏、TalkBack 与触控流程；真机离线，未写入设备通过。

## 2026-12-23 · 阶段 E 轨迹驱动的步骤练习

- 新增 `StepPractice.kt`：用已有确定性轨迹生成「当前状态 + 伪代码 + 预测下一步」练习，覆盖二分边界、最小堆、并查集、拓扑排序、单调栈、零钱兑换、区间贪心、前缀和、差分数组 9 类，每类两种固定 seed 变式；其余交互保留静态选择题兜底。
- 技能面板先渲染步骤练习：显示数组 / 堆 / 并查集 / 入度 / dp / 区间状态与对应伪代码行，答对后给出局部解释并进入同步的新状态；支持上一步、下一步、重置、错答重选。`CourseAttempt.practiceStep` 随 `LearningStore` 持久化，离开课程再回来仍在原步骤；内容版本变化时随旧记录一起失效。
- 验证：`StepPracticeTest` 8 项覆盖 9 类变式、代码行范围、选项唯一、确定性、以及二分 / 堆 / 拓扑 / 单调栈 / 零钱兑换的题目来源；`PracticeTest` 继续验证全部 23 类交互的静态兜底与状态收敛。正式 Debug / Trial 共 152 项 JVM 测试通过。
- 设备未验：步骤面板的触控、屏幕阅读器朗读顺序和跨页恢复。

## 2026-12-23 · 阶段 D 先修依赖与今日路径

- `CourseLesson` 新增稳定 `prerequisiteIds`，23 门课逐课核对后写入课程资产；加载时校验引用存在、无自环、无循环，Python 测试再从 JSON 独立校验一次。
- 新增 `TodayPath.kt`：按到期复习 → 未解决错因 → 已开始未完成 → 先修就绪新课生成 2–3 项固定顺序任务，排除已掌握与已完成课程，同一课不重复；先修未满足的课给出解锁说明。无历史记录时从最靠前的可学课程开始；建议关闭时返回空。
- 首页改为「今日路径」面板，显示每项理由、时长与完成度，支持暂停 / 恢复、跳过、关闭建议；当天任务 ID、暂停和跳过状态持久化，换日或任务集变化时自动重建。
- 验证：`TodayPathTest` 10 项覆盖依赖校验、无历史、到期优先、错因理由、已掌握排除、先修阻塞、跳过 / 暂停 / 恢复、稳定顺序和关闭建议。正式 Debug / Trial 共 152 项 JVM 测试通过。
- 设备未验：首页路径面板在窄屏、大字号和 TalkBack 下的实际表现。

## 2026-12-23 · 阶段 C 单调栈与零钱兑换微课

- 课程包由 20 门增至 22 门，新增「单调栈的下一个更大元素」（栈与队列）与「零钱兑换的最少硬币」（动态规划）。两课分别用 `MonotonicTrace` / `CoinTrace` 单份轨迹驱动数组、栈 / dp 表、步骤文字与伪代码行。
- 单调栈覆盖无更大元素的递减数组、连续出栈的递增数组和相等不算更大的重复值；零钱兑换覆盖 `[1,3,4]` 凑 6 元的贪心反例、`[2,4]` 凑 7 元不可达和金额 0。主例与必做场景走完后开放检查，错答有专门提示且可改选。
- 新增 `nextGreater` / `minCoins`（BFS）独立实现。JVM `MonotonicDpCourseTest` 10 项覆盖逐场景对照、n ≤ 5 的 4 种取值穷举与 dp 逐金额 BFS 对照；Python `test_monotonic_dp_courses.py` 再穷举一次。阶段 B 的练习生成器与错因键同步覆盖两类新课。
- 正式 Debug / Trial 各 127 项 JVM 测试通过，Lint 各 0 错误、1 条既有 Kotlin 版本提示；Python 71 项（11 跳过）通过；`verify_mobile.py` 通过 22 门课程资产校验。
- 正式 Debug SHA-256 `f14b9fc64ab2ac62ee9b3d8f4da464d65caf8eb05162e411e6d3cf19027ade3d`（10,214,714 字节），Trial `feab10a890b68912718ae6b41d82539c652f3577f6a59460599537535d712627`（7,326,318 字节）。
- 设备：V2352A 隔离包完成单调栈主例、边界与重复值、检查题判分和零钱兑换主例；贪心反例、不可达、金额 0、1.5 倍字体、横屏、TalkBack 与技能面板练习因设备离线未验。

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
