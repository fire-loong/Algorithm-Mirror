# 学习证据与理解核对

本文记录的是当前 Debug 文本诊断：Android 经 `adb reverse` 连接开发电脑上的本地服务，由服务端按配置访问云端对话模型。它不是正式云端网关；OCR、视觉、Embedding 和 Rerank 尚未接入 Android。模型统一云端的目标数据流、MaaS 模型清单和迁移步骤见[云端模型接入与迁移任务书](cloud-model-integration.md)。

启动 `python -m server.health`，从同一台电脑请求 `POST http://127.0.0.1:8000/diagnosis`。下例由内置演示构造。

```json
{
  "values": [2, 5, 8, 11, 14, 19, 23],
  "target": 19,
  "condition": "inclusive",
  "operations": [{"step": 3, "choice": "left"}],
  "tested_condition": "strict",
  "answers": {"boundary_single": "compare"}
}
```

- `condition` 和 `tested_condition` 使用 `inclusive` 或 `strict`。没有测试记录时将 `tested_condition` 设为 `null`。
- `step` 是从零开始的轨迹步骤编号，只接受比较步骤。选择为 `left`、`match` 或 `right`。最多接收六条当前有效的操作记录。
- 验证任务模板由 Android 与服务端共用。候选包括闭区间边界、比较方向和可能的偶发误操作。系统从未作答题目中优先选择能区分现有候选的题目。
- 校验后返回 `observed_facts`、`candidate_causes`、`evidence_refs`、`next_question`、`confidence`、`unresolved`。执行结果和答案由程序推导，候选仍保持待确认。
- 纠正答案时用同一个任务编号更新 `answers` 后重新提交。撤销操作后提交当前仍有效的操作，事实及引用会重新生成。接口使用本次提交的数据计算结果。

## 可选 AI 建议

在**运行服务端的环境**中配置所用供应商的凭据。当前代码未设置 Provider 时默认使用 OpenAI；仓库 `.env.example` 已选择 MaaS 作为文本诊断的开发配置示例，只有无效占位符，真实密钥须在轮换后由服务端注入。请求中显式加入 `"use_model": true`。没有该选项时使用本地规则；没有可引用的观察时不会向模型发出请求。当前模型适配仅覆盖文本诊断，不能代表 OCR / 视觉 / 检索模型均已接入。

| `MODEL_PROVIDER` | 凭据环境变量 | 可选模型变量 | 默认模型 |
| --- | --- | --- | --- |
| `openai`（默认） | `MODEL_API_KEY` | `MODEL_NAME` | `gpt-5.4-mini` |
| `xfyun-maas` | `MAAS_API_KEY` | `MAAS_MODEL_NAME` | `spark-x2.6` |

将 `MAAS_API_KEY` 设为平台密钥本身，服务会添加请求头。讯飞通过 Chat Completions 返回候选 JSON 并由现有本地验证器检查。关闭深度思考以给短格式诊断留出预算。当前模型实测范围见 [讯飞接口验收](spark-verification.md)。[讯飞 Chat 协议](https://maas.xfyun.cn/document/guide/3%E3%80%81API%20%E6%8E%A5%E5%8F%A3/3.1%20%E6%98%9F%E7%81%AB%E6%A8%A1%E5%9E%8B%20API/3.1.1%20Chat.html)

模型请求只包含支撑候选的事实编号、类型、选项或数值，以及可选候选编号和引用。OpenAI 路径使用 Responses API 的结构化输出，并设置 `store: false`。模型可以重排已有候选。服务端校验每条引用，直接提供事实、置信状态、待核对状态和程序选出的下一题。[Responses 结构化输出](https://developers.openai.com/api/docs/guides/structured-outputs?api-mode=responses)

超时、无效响应、拒答、服务不可用及未配置密钥时，`source` 为 `rules`，仍返回练习。通过 `model_status` 可区分具体状态。鉴权失败返回 `http_401`，接口仍返回本地结果。

命令行测试可以使用 `python -m unittest discover -s tests -p "test_diagnosis.py" -v`。HTTP 验收包括拒绝无效 JSON、超大请求和伪造执行证据。模型模拟测试使用 `python -m unittest discover -s tests -p "test_model_diagnosis.py" -v`。

配置有效服务端凭据后执行在线测试。测试只使用合成示例，并要求收到实际模型结果。

```powershell
$env:RUN_LIVE_MODEL_TEST = '1'
python -m unittest discover -s tests -p "test_model_live.py" -v
```

## Android 真机核对

实验页右上角进入「理解核对」。打开课程学习或竞赛训练后，应用保存本次实验的作答，可在「已作答」中修改。三个任务及参考结果可离线使用。

要在 Debug APK 上试用模型建议，先在电脑启动 `python -m server.health`，再执行 `adb reverse tcp:8000 tcp:8000`。手机的「请求 AI 建议」入口通过回环地址连接电脑的本地服务。模型未配置时可观察规则降级和证据引用。测试完成后可执行 `adb reverse --remove tcp:8000` 移除转发。
