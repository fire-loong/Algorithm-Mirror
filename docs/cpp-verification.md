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

## 当前执行边界

Windows 作业对象将工作进程及其后代纳入资源上限，工作进程获得父进程许可后才启动编译器或程序。每次编译使用独立的临时目录，退出时移除编译产物。关闭作业对象终止仍存活的后代。[Windows 作业对象文档](https://learn.microsoft.com/en-us/windows/win32/procthread/job-objects)

| 阶段 | 实际经过时间 | 合计用户态 CPU 时间 | 作业提交内存 | 捕获输出合计 | 作业进程数 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 编译 | 20 秒 | 25 秒 | 768 MiB | 64 KiB | 12 |
| 执行 | 2 秒 | 3 秒 | 128 MiB | 16 KiB | 2 |

目前工具入口只接受预置标识。输入整数仅通过标准输入传给 C++ 程序。运行环境使用显式的环境变量列表。Windows 作业对象提供资源控制，文件系统和网络隔离尚未验证，因此任意 C++ 源码上传与 HTTP 执行接口保持关闭。当前 C++ 测试只记录程序输入和输出，Android 中的变量及代码行回放仍由内置 Kotlin 模型生成。
