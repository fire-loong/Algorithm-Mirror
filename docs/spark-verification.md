# 讯飞模型实测

使用合成文本和本地生成的无个人信息测试图。每项仅核对对应接口的基本功能，记录实际响应和可核查的样例结果。2026-12-19 复核。

| 接口及模型 | 本次结果 |
| --- | --- |
| Chat · `spark-x2.6`、`spark-x2.6-4b`、`spark-x2.6-1.7b` | HTTP 200，均输出了预期的算术 JSON。 |
| Chat 图片 · `spark-x2.6` | HTTP 200。开启思考的请求达到输出上限，关闭思考后正常结束，未识别测试图左上角红色。 |
| OCR · `xopdeepseekocr`、`xoppaddleocrv16`、`xophunyuanocr` | HTTP 200，均读出测试图中的 `MIRROR 2026`。2026-12-19 经本地网关对中文合成题面复测：`xophunyuanocr` 内容最完整，选为默认；`xoppaddleocrv16` 可用；`xopdeepseekocr` 出现多余说明与符号误读，详见[识别记录](ocr-evaluation.md)。 |
| Embedding · `xop3qwen8bembedding` | HTTP 200，产生 768 维数值向量。 |
| Rerank · `xop3qwen8breranker` | HTTP 200，按相关性分数排序后，二分查找文档位于第一。 |
| 图像理解 WebSocket · `imagev3` | 两次握手均返回 HTTP 401，错误为签名不匹配。服务端时间与本机的差约 1 秒。资源包 QPS 为 2，剩余 1,995,945 tokens，有效期至 2027-06-06。 |

诊断服务使用经过真实集成测试的 `spark-x2.6` 文本接口。OCR、向量、重排和图像端点仅进行了接口验证，图像 WebSocket 仍未打通。

## 配置来源

开发机的模型参数保存在项目根目录 `model.json`，该文件已被版本库忽略。服务端按以下环境变量读取，不得把值写入源码或文档：

```powershell
$env:MODEL_CONFIG_FILE = "model.json"   # 可选，缺省读取项目根目录同名文件
$env:MAAS_API_KEY = "<由 model.json 或 Secret 注入>"
$env:SPARK_IMAGE_APPID = "<图像理解应用 appid>"
$env:SPARK_IMAGE_API_KEY = "<图像理解应用 api_key>"
$env:SPARK_IMAGE_API_SECRET = "<图像理解应用 api_secret>"
```

MaaS Bearer 与图像 WebSocket 的三件套是两套独立凭据，不能互相替代。QPS、额度与有效期等非敏感参数记录在[云端模型接入与迁移任务书](cloud-model-integration.md)。

在运行服务端的环境设置 `MODEL_PROVIDER=xfyun-maas` 和有效的 `MAAS_API_KEY`，可选 `MAAS_MODEL_NAME`。然后设置 `RUN_LIVE_MODEL_TEST=1`，执行以下测试。

```powershell
python -m unittest discover -s tests -p "test_model_live.py" -v
```

[MaaS Chat 接口](https://maas.xfyun.cn/document/guide/3%E3%80%81API%20%E6%8E%A5%E5%8F%A3/3.1%20%E6%98%9F%E7%81%AB%E6%A8%A1%E5%9E%8B%20API/3.1.1%20Chat.html) · [Embedding 与 Rerank 接口](https://www.xfyun.cn/doc/spark/Embedding%26Rerank%E6%9C%8D%E5%8A%A1_HTTP%E5%8D%8F%E8%AE%AE.html) · [图片理解与签名说明](https://www.xfyun.cn/doc/spark/ImageUnderstanding.html)
