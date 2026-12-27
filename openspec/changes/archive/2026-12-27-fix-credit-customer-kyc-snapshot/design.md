# Design

## Context

身份核验结果的权威来源是 `credit_identity_verification`；客户快照 `credit_customer` 保存展示用 KYC 流程状态、客户业务状态、KYC 等级和完成时间。当前资料更新路径每次调用 `buildCustomerHead()` 都会构造 `process_status=PENDING`、`biz_status=POTENTIAL` 的新实体后整行 `updateById`。MyBatis-Plus 默认忽略 null 字段，因此 `kyc_level`、`kyc_completed_time` 被保留，而 `process_status`、`biz_status` 被覆盖，正好形成“KYC 已通过但流程待处理/客户正常”的不一致快照。前端共享状态标签缺少身份核验状态 `PASS` 等映射。

## Goals / Non-Goals

**Goals:**
- 资料保存、草稿更新与正式提交不再覆盖已有客户快照的 KYC 和业务状态字段。
- 提供可重复执行的历史快照回刷 SQL，修复已被覆盖的存量数据。
- 后管页面能正确展示 KYC 流程状态和身份核验状态中文标签。

**Non-Goals:**
- 不改变身份核验表作为 KYC 权威来源的架构，不新增同步表或事件。
- 不调整客户快照表结构、接口契约或现有状态枚举。
- 不把 KYC 流程状态写入逻辑扩展到无关的进件/用信状态机。

## Decisions

1. **更新已有快照时复制状态字段**
   - 在 `CreditIntakeServiceImpl` 统一封装已有客户资料头合并逻辑：新插入客户仍使用 `PENDING/POTENTIAL` 默认值；更新已有客户时复制已有 `processStatus`、`bizStatus`、`kycLevel`、`kycCompletedTime`，只刷新姓名、证件、联系方式、征信评分等资料字段。
   - 草稿保存/版本正式提交共用的 `saveVersionedProfile` 和分期正式资料提交路径都使用同一逻辑，避免两处行为漂移。
   - 备选方案是改为只更新资料字段的局部 SQL，但需要逐字段维护且容易漏字段；复用实体更新并显式保留状态更贴合现有 MyBatis-Plus 写法。

2. **历史数据按身份核验事实回刷**
   - 提供 MySQL、PostgreSQL 增量脚本：仅当同一申请存在有效必需核验记录且全部为 `PASS` 时，将 `credit_customer.process_status` 更新为 `PASS`；`biz_status` 仅在为空或 `POTENTIAL` 时推进为 `NORMAL`，不覆盖冻结、黑名单、注销等人工状态。
   - 脚本通过 `NOT EXISTS` 保证幂等，可重复执行。执行前建议备份 `credit_customer`；回刷为数据修复，不提供自动回滚脚本以免覆盖人工状态。

3. **前端共享标签补齐核验状态**
   - 在 `creditBusiness.ts` 补充 `PASS`、`PENDING_REVIEW`、`REJECT`、`TECHNICAL_FAILURE` 的中文标签与色调，使 KYC 流程列在保留原始编码时也能展示业务语义；未知编码仍回退原值。

## Risks / Trade-offs

- [已有客户快照状态本身为空] → 合并时仅在现有值非空时保留，否则沿用新构造实体的默认值，避免把状态写成 null。
- [历史回刷误改人工业务状态] → 业务状态仅从空/`POTENTIAL` 推进到 `NORMAL`，其他值保持不变。
- [前端状态标签影响其他信用域列表] → 仅新增缺失编码映射，不修改已有编码标签与色调。

## Migration Plan

1. 发布包含 `CreditIntakeServiceImpl` 修复的后端版本。
2. 备份 `credit_customer` 后执行对应的 MySQL 或 PostgreSQL 回刷脚本；脚本可重复执行。
3. 发布前端状态标签更新。
4. 使用目标申请核对 `credit_customer` 与 `credit_identity_verification` 状态一致。
