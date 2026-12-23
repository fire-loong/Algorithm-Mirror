# 项目协作说明

- 开始前读取 `README.md` 和 `docs/current-status.md`。只按当前任务继续读取对应的源码、操作指南或测试说明。
- 不要默认读取整份历史开发日志或过期开发提示词；需要追溯时查 Git 提交和 `docs/development-log.md`。
- 以源码和当前验收报告为准。计划、OCR 评估、真机验证、自动化测试和真实学生试用是不同证据，不能互相替代。
- 当前六阶段续开发已完成；云端模型网关与 Android 云端 OCR 已接入，APK 不再包含 Tesseract 或本地模型，Trial 已声明 INTERNET。云端迁移已在 V2352A / Android 16 通过真机验收，详见 `docs/device-cloud-acceptance.md`。用户要求所有模型推理改用云端，并暂缓真实学生试用。小组件尚未在 vivo 原生桌面确认；项目材料未记录真实学生试用结果。
- 云端模型迁移的现状、目标数据流、模型清单和交给 Astra 的提示词以 `docs/cloud-model-integration.md` 为准。任何模型凭据仅能由服务端 Secret / 环境变量提供，不得进入 Android 包、仓库、日志或文档。
- 当前课程包共 23 门微课：在 22 门基础上新增「区间调度的贪心选择」。课程使用确定性轨迹、逐步预测和本机变式；课程资产含稳定 `prerequisiteIds`，加载时校验引用、自环和循环。9 类交互的换题练习已是轨迹驱动的步骤练习；首页按先修与复习状态生成「今日路径」。设备复验结果以 `docs/android-verification.md` 为准。
- 修改功能后更新对应操作/验收文档和 `docs/current-status.md`。不要把未运行的构建、未完成的真机步骤或未开展的试用写成已验证。
