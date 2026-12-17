# 工程验收与本地部署

## 构建和启动

安装 JDK 17 或 21、Android SDK Platform 35 与 Build Tools 34.0.0。Windows 环境执行以下命令，首次构建需要准备依赖。本机已有依赖缓存时可加 `--offline`。

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
adb devices -l
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n com.algorithmmirror/.MainActivity
```

若 ADB 安装等待系统确认，可将 APK 传入手机下载目录，由系统安装器进行覆盖安装。确认设备端的包名为 `com.algorithmmirror`，并比较本机和设备 APK 的 SHA-256。

内置实验、练习与面试可在离线环境使用。调试模型时，在电脑项目根目录用 Python 3.10 或更新版本运行 `python -m server.health`，用 `adb reverse tcp:8000 tcp:8000` 将设备端回环地址转发到电脑，验收后撤销本次转发。服务默认绑定 `127.0.0.1`。提供方凭据通过电脑端环境变量注入。Windows MSVC 预置 C++ 工具使用独立命令行入口。[模型配置](diagnosis.md) · [预置 C++ 测试](cpp-verification.md)

## 异常路径

| 场景 | 可核对的状态 |
| --- | --- |
| Android Debug 无本地转发或服务不可达 | 理解核对显示本地服务暂不可用，内置题可继续。面试保留本地追问。 |
| 模型或本地服务超时 | 诊断显示超时和本地规则提示。面试保留当前本地追问并标注超时来源。后端模型超时用模拟响应复验。 |
| 示例有错答 | Android 同时显示参考值、实际值、通过数及错误条件基线。闭区间修正前为 4/7，修正后为 7/7。 |
| C++ 编译失败、执行异常、超时或输出超限 | 命令行结果保留明确状态，集成测试使用内置夹具触发。[预置 C++ 状态与执行上限](cpp-verification.md) |
| 二分查找中断 | 最近一次练习保存在本机。启动后从首页继续，可恢复所选用例、轨迹游标、预测、内置测试条件与已交核对作答。二分查找、专项练习和面试可从训练菜单一起清除。 |

## 响应时间与数据量

测试服务运行于本机 Windows 和 Python 3.13。每个请求预热 1 次，随后每项顺序采样 30 次，记录 HTTP 客户端发起到读取完毕的时间。P95 取排序后的第 29 项。请求使用合成示例和本地规则。字节数是 UTF-8 应用正文，测量范围为本机回环 HTTP，不含报头、TCP 开销或提供方流量。

| 接口 | 中位数 | P95 | 请求与响应正文 |
| --- | ---: | ---: | ---: |
| `GET /health` | 3.31 ms | 26.74 ms | 0 / 44 B |
| `POST /diagnosis` | 3.61 ms | 16.39 ms | 121 / 743 B |
| `POST /interview-followup` | 3.25 ms | 25.97 ms | 55 / 85 B |

收集手机启动时间可从 `adb shell am start -W -n com.algorithmmirror/.MainActivity` 读取 `TotalTime`，每次采样前以 `am force-stop` 停止目标应用。启动后用 `adb shell dumpsys meminfo com.algorithmmirror` 读取总 PSS。运行时 CPU、内存和输出的判题配额见 [C++ 验证说明](cpp-verification.md#当前执行边界)。

V2352A 真机使用 Android 16（API 36）。Debug APK 为 11,296,172 B，SHA-256 为 `e9ffa0e0df72b7682a16705fbc645d2342def8299110a0f36a4157ed3cfff2d4`。连续五次首页冷启动为 375、400、448、405、434 ms，中位数 405 ms。第五次启动后首页总 PSS 为 71,601 KiB，RSS 为 197,324 KiB。此处为单设备工程采样。

该构建实测强制停止后恢复到第 4 步，保留理解核对作答。未连接本地服务时出现可继续内置题的提示。真机对照代码测试通过数为 4/7 和 7/7。横屏复验了双栏、回放步骤恢复和代码横向滚动。
