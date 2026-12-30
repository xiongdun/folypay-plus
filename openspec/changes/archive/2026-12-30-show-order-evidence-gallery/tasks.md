# Tasks

## 1. 数据与权限种子

- [x] 1.1 在 mall 库增量脚本新增 `order_evidence_access_audit` 表及索引（audit_id、actor_type、actor_id、store_id、order_no、category、evidence_code、action、allowed、reason、request_id、create_time），并同步实体与 Mapper；用迁移测试或 SQL 校验脚本确认表结构与索引存在。
- [x] 1.2 在 system 库新增 `mall:order:evidence:query` 权限点并挂到订单管理菜单下；查询 `sys_menu` 确认权限记录存在且可由角色授权，同时更新初始化 SQL 脚本保持环境一致。

## 2. Resource 通用订单影像短期访问

- [x] 2.1 扩展短期授权存储并新增内容端点 `/resource/order-evidence/files/content`，支持 `store/evidence/{orderNo}/`、`credit/identity/{customerId}/{orderNo}/`、`credit/contract/{customerId}/{orderNo}/` 三类前缀并按前缀选择对应解密密钥，内存解密后 `no-store` 返回；新增 Dubbo 方法按 `orderNo + resourceRef` 签发预览地址；用单元测试覆盖有效 key、过期 key、跨订单 key、非法前缀与两条解密密钥路径。
- [x] 2.2 拒绝模拟占位引用 `oss://credit/identity/mock/...` 和其他非图片引用签发请求，返回明确错误或不可用原因；用单元测试断言占位引用不会签发地址也不会读取 OSS。

## 3. Credit 订单影像证据只读汇总

- [x] 3.1 在 `RemoteCreditService` 新增 `getOrderEvidenceAssets(mallOrderNo)` 及实现：读取最新申请版本 `documents` 的 INE 正/反面引用、有效身份验证的 LIVENESS/FACE_MATCH 记录、`OFFER_SIGN_*` 命令的签名引用，返回编码、引用、状态、时间；H2/单元测试覆盖完整数据、缺失项与模拟占位标记。
- [x] 3.2 判定 mock 占位与缺失项为不可用原因码（`MOCK_PLACEHOLDER`/`MISSING`），FACE_MATCH 复用本订单活体采集引用且活体不可用时同步不可用；用测试断言这些规则，不把占位串标记为可预览。

## 4. Mall 门店与后台影像目录接口、权限与日志

- [x] 4.1 在门店工作台新增 `GET /mall/store/workbench/orders/{orderNo}/evidence-assets`：校验订单属于当前门店，合并 credit 汇总与 `store_evidence` 最新版本车辆照片，按四类返回目录与短期预览地址；测试覆盖本店订单、跨店订单拒绝、仅部分影像上传时的完整目录。
- [x] 4.2 在后台新增 `GET /mall/order/{orderId}/evidence-assets` 并使用 `@SaCheckPermission("mall:order:evidence:query")`；测试覆盖有权限返回目录、仅有 `mall:order:query` 时拒绝且不泄露目录。
- [x] 4.3 目录查询与预览地址签发均写入 `order_evidence_access_audit`（成功与被拒绝都记录，内容不含影像、完整证件号或对象地址）；测试断言门店与后台访问日志字段及脱敏内容。

## 5. 前端共享影像画廊与入口接入

- [x] 5.1 新增共享 `OrderEvidenceGallery` 组件，按证件照/活体/合同签署/车辆照片分类展示缩略图、不可用占位与点击放大查看，并补齐中文/西语/英语文案；组件测试覆盖分类渲染、空态、占位态与预览打开。
- [x] 5.2 修复预览地址解析：前端将以 `/resource/` 开头的地址拼接到 API 网关基址而不是当前页面域名；单元测试覆盖绝对地址与相对地址两种情况。
- [x] 5.3 门店订单详情接入影像目录与画廊（替换只显示文字的车辆证据区），后台订单详情弹窗仅在具备 `mall:order:evidence:query` 权限时加载影像区；前端测试断言门店页面调用新接口并渲染画廊、无权限时不请求后台影像接口。

## 6. 端到端验证

- [ ] 6.1 在测试环境用已完成订单 `MSED7F7583FA10E22673AC0C8F` 验证门店订单详情可看到证件照两张、活体占位说明、签名和五张车辆照片缩略图，点击可放大且无破图，并确认访问日志已落库。
- [ ] 6.2 用具备与不具备 `mall:order:evidence:query` 权限的后台账号分别验证后台订单详情影像区展示与拒绝行为，并确认访问日志已落库。
- [x] 6.3 运行相关后端与前端测试套件，确认全部通过且既有交付/提车流程测试无回归。

## Workflow follow-up

- 变更完成后归档 OpenSpec 变更并同步更新主规范。
