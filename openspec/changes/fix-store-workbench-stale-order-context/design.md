# Design

## 前端上下文切换

- `processNo` 变化（且并非首次恢复）时清空 `verified`、`orderNo`、提示和状态标签，并立即保存恢复上下文；「发起订单」区域随 `verified` 隐藏，旧订单提示和收款/交付区域随 `orderNo` 隐藏。
- `refreshStatus` 读取完整状态 `{code, label, orderNo}`：`code !== PENDING` 表示已到店；响应包含 `orderNo` 字段时以其为准（空值清掉旧订单号）。请求返回前若流程编号已变化则丢弃响应，避免异步竞态。
- 页面挂载时只要恢复了流程编号就查询状态，以便在新标签页或刷新后用服务端事实恢复核验与订单号；验证成功与订单创建成功后同样回查状态。
- 幂等请求号存储键改为 `visit:{processNo}`、`order:{processNo}`、`collect:{orderNo}`、`delivery:{orderNo}`、`online-refund:{orderNo}`，避免切换流程或订单后复用旧请求号。

## 服务端状态语义

- `StorePurchaseStatusService` 按 `orderId` 倒序查询关联订单，并以第一笔非 `CANCELLED` 订单作为当前有效订单返回 `orderNo`；没有有效订单时返回 `null`。已取消尝试仍参与流程流转判断但不阻止员工为恢复到 `AT_STORE` 的流程创建新订单。
- 状态码保持原有粗粒度映射，不改变各命令的服务端门禁。
