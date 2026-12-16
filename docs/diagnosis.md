# 学习证据与理解核对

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

命令行测试可以使用 `python -m unittest discover -s tests -p "test_diagnosis.py" -v`。HTTP 验收包括拒绝无效 JSON、超大请求和伪造执行证据。
