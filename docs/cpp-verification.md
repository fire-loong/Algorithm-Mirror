# 本地 C++ 编译与验证

在 Windows 的 **x64 Native Tools Command Prompt for Visual Studio** 打开项目，确认有 Python 3.10 或更新版本，然后在项目根目录运行。

```powershell
python -m server.judge check correct --values 5 --target 5
python -m server.judge check strict-boundary --values 5 --target 5
python -m unittest discover -s tests -v
```

`correct` 为参考闭区间实现，`strict-boundary` 用 `left < right` 定义循环。两次命令分别报告 `passed`（实际 0）及 `wrong_answer`（实际 -1）。传入不带元素的 `--values` 可测试空数组。

标准输入依次是 `N`、目标值和 `N` 个数组元素，以空白分隔。数组允许 0 至 64 个严格递增的有符号 32 位整数，目标也采用同一整数范围。标准输出应为单个整数，前后可带空白。独立的 Python 线性查找负责给出参考下标。报告另含标准输出、标准错误和子进程退出码。

| 报告状态 | 含义 |
| --- | --- |
| `passed` | 输出符合规格及参考结果 |
| `wrong_answer` | 输出格式或下标不符合规格 |
| `compile_error` | 编译失败或缺少编译产物 |
| `runtime_error` | 运行进程异常退出 |
| `timeout` | 工作阶段超过实际经过时间限制 |
| `output_limit` | 标准输出和标准错误的合计字节数超限 |

CLI 生成报告时以进程退出码 0 结束，判题结果读取 `report.status`。参数或基础设施错误通过标准错误报告并返回 2。

## 搜索、缩减与重放

```powershell
python -m server.judge find strict-boundary --seed 2026 --max-cases 32 --max-shrink-checks 16
python -m server.judge find correct --seed 2026 --max-cases 8
```

- 默认最多测试 32 个输入。最多一半向上取整分给边界阶段，先执行常规、空数组、单元素、首尾以及 Int32 极值，再在元素域 `[-2,2]` 上枚举长度 0 至 2 的有序数组，目标域为 `[-3,3]`。
- 随机阶段消耗余下预算，长度为 0 至 12，元素域为 `[-64,64]`，目标域为 `[-65,65]`。数组内元素互异，跨次抽样可重复。报告含种子、各阶段实际检查数和输入范围。
- 找到错答后尝试删除连续片段，并保留仍能复现错答的输入。缩减使用独立预算，目标值保持不变。结果含原始输入、缩减后的输入及实际输出。默认演示保留 `[5]`，因为删除唯一元素后不再复现。
- `found` 表示已得到可重放的错答案例，`not_found` 表示已执行的预算内未检出，`execution_error` 表示因其他执行状态终止。报告中的测试数量以实际执行为准。

复制 JSON 中 `replay_id` 的完整值，作为 `python -m server.judge replay` 的参数。重放标识保存预置程序、归一化源码指纹及精确输入。源码指纹不一致时请求会在编译前被拒绝。

## 当前执行边界

Windows 作业对象将工作进程及其后代纳入资源上限，工作进程获得父进程许可后才启动编译器或程序。每次编译使用独立的临时目录，退出时移除编译产物。关闭作业对象终止仍存活的后代。[Windows 作业对象文档](https://learn.microsoft.com/en-us/windows/win32/procthread/job-objects)

| 阶段 | 实际经过时间 | 合计用户态 CPU 时间 | 作业提交内存 | 捕获输出合计 | 作业进程数 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 编译 | 20 秒 | 25 秒 | 768 MiB | 64 KiB | 12 |
| 执行 | 2 秒 | 3 秒 | 128 MiB | 16 KiB | 2 |

目前工具入口只接受预置标识。输入整数仅通过标准输入传给 C++ 程序。运行环境使用显式的环境变量列表。Windows 作业对象提供资源控制，文件系统和网络隔离尚未验证，因此任意 C++ 源码上传与 HTTP 执行接口保持关闭。当前 C++ 测试只记录程序输入和输出，Android 中的变量及代码行回放仍由内置 Kotlin 模型生成。
