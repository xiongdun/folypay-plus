# Tasks

## 1. 后端客户快照更新修复

- [x] 1.1 修改 `CreditIntakeServiceImpl`：已有客户快照更新时保留 `processStatus`、`bizStatus`、`kycLevel`、`kycCompletedTime`，覆盖 `saveVersionedProfile` 与分期正式资料提交路径；新增客户仍初始化 `PENDING/POTENTIAL`
- [x] 1.2 在 `CreditIntakeServiceImplTest` 增加回归测试，验证草稿/版本资料保存和正式资料提交后 KYC 字段与客户业务状态不被覆盖，同时资料字段正常刷新

## 2. 历史数据回刷脚本

- [x] 2.1 新增 MySQL 与 PostgreSQL 回刷脚本，按有效必需身份核验全部 `PASS` 修正 `credit_customer` 的 `process_status` 和空/`POTENTIAL` 的 `biz_status`，保证幂等且不覆盖冻结、黑名单、注销状态
- [x] 2.2 检查回刷脚本语法与筛选条件，确认不会修改未完成全部必需核验的客户快照

## 3. 前端状态展示

- [x] 3.1 在 `creditBusiness.ts` 补充 `PASS`、`PENDING_REVIEW`、`REJECT`、`TECHNICAL_FAILURE` 的中文标签和色调映射
- [x] 3.2 更新前端共享状态测试，验证新增标签、色调和未知编码回退行为

## 4. 验证

- [x] 4.1 运行 `folypay-credit` 后端回归测试并确认通过
- [x] 4.2 运行前端共享状态测试与信用域相关测试并确认通过
- [x] 4.3 运行 `openspec validate fix-credit-customer-kyc-snapshot --type change --strict` 并通过
