# 图片 OCR 评估

第六阶段先交付文字与链接分享。图片的系统选择、识别和结果确认仍处于评估阶段，应用的系统分享入口接收 `text/plain` 和 `text/uri-list`。

## 采集和识别选项

| 选项 | 适用条件 | 需要核对 |
| --- | --- | --- |
| Android 系统照片选择器 | 用户主动挑选单张算法题图片，只授予本次选图所需的访问范围 | 覆盖最低 API 24 与当前 Android 16 真机，检查系统选择器与 `ACTION_OPEN_DOCUMENT` 回退，并测试取消、读取失败、大图方向和进程恢复。 [Android 照片选择器](https://developer.android.com/training/data-storage/shared/photo-picker) |
| 内置中文 ML Kit 模型 | 可作为 Android 离线识别候选。官方估算每种文字、每个架构约增加 4 MB，模型随应用安装 | 在目标手机、无网络和无模型下载条件下测冷启动、峰值内存、APK 体积及精度。当前 Gradle 缓存无该依赖，本阶段未接入或在 Android 实测。 [ML Kit 文字识别](https://developers.google.com/ml-kit/vision/text-recognition/v2/android) |
| Google Play 服务按需模型 | 安装包更小，首次使用依赖设备侧下载 | 不适用于 Trial 的首次离线识别要求。 [ML Kit 模型安装方式](https://developers.google.com/ml-kit/tips/installation-paths) |
| 讯飞 MaaS OCR | 先前接口验证中，三款 OCR 都读出合成测试图上的 `MIRROR 2026` | 该结果只验证一张英文图，不能代表中文算法题、代码或数学表达式的正确率。本阶段没有上传图片。若接入开发版，需在上传前说明服务商、发送内容并让用户逐次确认。 [历史接口验证](spark-verification.md) |

## 原型验收用例

| 样例 | 必须核对的信息 |
| --- | --- |
| 中文题面 | `1 ≤ n ≤ 10^5`、负数、段落、输入与输出标题。 |
| C++ 和伪代码 | `if (left <= right)`、`node->next`、行序与缩进、`0/O` 和 `1/l`。 |
| 数学表达式及图边权 | `O(n log n)`、`w[u][v] >= 0`、下标与权重。 |
| 同一题的倾斜、阴影和低分辨率版本 | 比较关键符号、漏行和误分段，记录识别耗时及机型。 |

候选原型应在用户主动选图后显示原图与可编辑识别结果。用户核对并确认前，结果只作为预览。照抄准确率和关键符号命中要分别记录，字符平均准确率无法说明 `<=` 是否被识别为 `<`。确认页的取消、重选、识别失败、修正和离线流程全数通过后，再考虑将原型纳入 Trial。
