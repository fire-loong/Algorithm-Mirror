# 讯飞模型实测

使用合成文本和本地生成的无个人信息测试图。每项仅核对对应接口的基本功能，资料记录实际响应和可核查的样例结果。

| 接口及模型 | 本次结果 |
| --- | --- |
| Chat · `spark-x2.6`、`spark-x2.6-4b`、`spark-x2.6-1.7b` | HTTP 200，均输出了预期的算术 JSON。 |
| Chat 图片 · `spark-x2.6` | HTTP 200。开启思考的请求达到输出上限，关闭思考后正常结束，未识别测试图左上角红色。 |
| OCR · `xopdeepseekocr`、`xoppaddleocrv16`、`xophunyuanocr` | HTTP 200，均读出测试图中的 `MIRROR 2026`。 |
| Embedding · `xop3qwen8bembedding` | HTTP 200，产生 768 维数值向量。 |
| Rerank · `xop3qwen8breranker` | HTTP 200，按相关性分数排序后，二分查找文档位于第一。 |
| 图像理解 WebSocket · `imagev3` | 两次握手均返回 HTTP 401，错误为签名不匹配。服务端时间与本机的差约 1 秒。 |

诊断服务使用经过真实集成测试的 `spark-x2.6` 文本接口。OCR、向量、重排和图像端点仅进行了接口验证。

在运行服务端的环境设置 `MODEL_PROVIDER=xfyun-maas` 和有效的 `MAAS_API_KEY`，可选 `MAAS_MODEL_NAME`。然后设置 `RUN_LIVE_MODEL_TEST=1`，执行以下测试。

```powershell
python -m unittest discover -s tests -p "test_model_live.py" -v
```

[MaaS Chat 接口](https://maas.xfyun.cn/document/guide/3%E3%80%81API%20%E6%8E%A5%E5%8F%A3/3.1%20%E6%98%9F%E7%81%AB%E6%A8%A1%E5%9E%8B%20API/3.1.1%20Chat.html) · [Embedding 与 Rerank 接口](https://www.xfyun.cn/doc/spark/Embedding%26Rerank%E6%9C%8D%E5%8A%A1_HTTP%E5%8D%8F%E8%AE%AE.html) · [图片理解与签名说明](https://www.xfyun.cn/doc/spark/ImageUnderstanding.html)
