# Legacy SQL archive

本目录仅保留历史基线、增量、升级和回滚脚本，**不要从这里执行初始化**。
全新建库/重置请使用 `script/sql/README.md` 中的三个方言重建入口。

共归档 105 个 SQL 文件。分类统计：MySQL 有效来源（已合并） 40 个；Oracle 方言参考（已被最终重建脚本整合） 3 个；PostgreSQL 方言参考（已被最终重建脚本整合） 25 个；data-migration 1 个；rollback 35 个；upgrade-only 1 个

| 原文件 | 分类 | 去向 / 说明 |
|---|---|---|
| `oracle/oracle_ry_cloud.sql` | Oracle 方言参考（已被最终重建脚本整合） | system（最终结构由统一模型统一生成并补齐 AI） |
| `oracle/oracle_ry_job.sql` | Oracle 方言参考（已被最终重建脚本整合） | system（最终结构由统一模型统一生成并补齐 AI） |
| `oracle/oracle_ry_workflow.sql` | Oracle 方言参考（已被最终重建脚本整合） | system（最终结构由统一模型统一生成并补齐 AI） |
| `postgres/postgres_ry_ai.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | system（最终结构由统一模型生成；旧脚本仅供追溯） |
| `postgres/postgres_ry_cloud.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | system（最终结构由统一模型生成；旧脚本仅供追溯） |
| `postgres/postgres_ry_credit.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | credit（最终结构与 MySQL 对齐；旧脚本仅供追溯） |
| `postgres/postgres_ry_credit_admin.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | credit（最终结构与 MySQL 对齐；旧脚本仅供追溯） |
| `postgres/postgres_ry_credit_admin_menu.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | system（菜单/字典；旧文件部分功能最终由统一模型补齐） |
| `postgres/postgres_ry_credit_admin_menu_rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `postgres/postgres_ry_credit_admin_rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `postgres/postgres_ry_credit_identity_verification.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | credit（最终结构与 MySQL 对齐；旧脚本仅供追溯） |
| `postgres/postgres_ry_credit_identity_verification_rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `postgres/postgres_ry_credit_installment_cancel.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | credit（最终结构与 MySQL 对齐；旧脚本仅供追溯） |
| `postgres/postgres_ry_credit_installment_supplement.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | credit（最终结构与 MySQL 对齐；旧脚本仅供追溯） |
| `postgres/postgres_ry_credit_installment_supplement_rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `postgres/postgres_ry_credit_payment_channel.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | credit + mall（最终脚本拆分；mall_order 首付列仅保留在 mall 脚本） |
| `postgres/postgres_ry_credit_payment_channel_rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `postgres/postgres_ry_credit_risk_integration.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | credit（最终结构与 MySQL 对齐；旧脚本仅供追溯） |
| `postgres/postgres_ry_credit_status_audit.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | credit（最终结构与 MySQL 对齐；旧脚本仅供追溯） |
| `postgres/postgres_ry_job.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | system（最终结构由统一模型生成；旧脚本仅供追溯） |
| `postgres/postgres_ry_risk.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | risk（最终结构与 MySQL 对齐；旧脚本仅供追溯） |
| `postgres/postgres_ry_risk_menu.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | system（菜单/字典；旧文件部分功能最终由统一模型补齐） |
| `postgres/postgres_ry_risk_rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `postgres/postgres_ry_workflow.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | system（最终结构由统一模型生成；旧脚本仅供追溯） |
| `postgres/ry-mall-credit-cancel.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | mall（最终结构与 MySQL mall 基线补齐） |
| `postgres/ry-mall-foal-channel-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `postgres/ry-mall-foal-channel.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | mall（最终结构与 MySQL mall 基线补齐） |
| `postgres/ry-mall-installment-journey-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `postgres/ry-mall-installment-journey.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | mall（最终结构与 MySQL mall 基线补齐） |
| `postgres/ry-mall-store-workbench-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `postgres/ry-mall-store-workbench.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | mall（最终结构与 MySQL mall 基线补齐） |
| `ry-ai.sql` | MySQL 有效来源（已合并） | system（含业务菜单/字典/客户端；未加入测试记录） |
| `ry-cloud.sql` | MySQL 有效来源（已合并） | system（含业务菜单/字典/客户端；未加入测试记录） |
| `ry-credit-admin-menu-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-credit-admin-menu.sql` | MySQL 有效来源（已合并） | system（含业务菜单/字典/客户端；未加入测试记录） |
| `ry-credit-admin-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-credit-admin.sql` | MySQL 有效来源（已合并） | credit（含已基线吸收字段的去重） |
| `ry-credit-contact-role-length-rollback.sql` | rollback | 仅回滚联系人角色列长度，不进入任何重建脚本 |
| `ry-credit-contact-role-length.sql` | MySQL 有效来源（已合并） | credit（既有环境扩展 `contact_role` 至 VARCHAR(32)；全新初始化已并入三方言重建脚本） |
| `ry-credit-dict.sql` | MySQL 有效来源（已合并） | system（含业务菜单/字典/客户端；未加入测试记录） |
| `ry-credit-identity-verification-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-credit-identity-verification.sql` | MySQL 有效来源（已合并） | credit（含已基线吸收字段的去重） |
| `ry-credit-identity-mock-switch-rollback.sql` | rollback | 仅回滚身份验证Mock动态开关，不进入任何重建脚本 |
| `ry-credit-identity-mock-switch.sql` | MySQL 有效来源（已合并） | system（既有环境补写`sys_config`默认关闭开关；全新初始化已并入三方言重建脚本） |
| `ry-credit-installment-cancel.sql` | MySQL 有效来源（已合并） | credit（含已基线吸收字段的去重） |
| `ry-credit-installment-supplement-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-credit-installment-supplement.sql` | MySQL 有效来源（已合并） | credit（含已基线吸收字段的去重） |
| `ry-credit-installment.sql` | MySQL 有效来源（已合并） | credit（含已基线吸收字段的去重） |
| `ry-credit-intake-migration.sql` | data-migration | 历史宽表到新明细表的数据迁移，仅用于存量数据；全新库不需要 |
| `ry-credit-loan-request.sql` | MySQL 有效来源（已合并） | credit（含已基线吸收字段的去重） |
| `ry-credit-payment-channel-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-credit-payment-channel.sql` | MySQL 有效来源（已合并） | credit + mall（已拆成单库对象；mall_order 首付列归 mall） |
| `ry-credit-risk-integration.sql` | MySQL 有效来源（已合并） | credit（含已基线吸收字段的去重） |
| `ry-credit-status-audit.sql` | MySQL 有效来源（已合并） | credit（含已基线吸收字段的去重） |
| `ry-credit.sql` | MySQL 有效来源（已合并） | credit（含已基线吸收字段的去重） |
| `ry-job.sql` | MySQL 有效来源（已合并） | system（含业务菜单/字典/客户端；未加入测试记录） |
| `ry-mall-credit-cancel.sql` | MySQL 有效来源（已合并） | mall |
| `ry-mall-foal-channel-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-mall-foal-channel.sql` | MySQL 有效来源（已合并） | mall |
| `ry-mall-installment-journey-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-mall-installment-journey.sql` | MySQL 有效来源（已合并） | mall |
| `ry-mall-installment-menu.sql` | MySQL 有效来源（已合并） | system（含业务菜单/字典/客户端；未加入测试记录） |
| `ry-mall-installment-recovery.sql` | MySQL 有效来源（已合并） | mall |
| `ry-mall-installment.sql` | MySQL 有效来源（已合并） | mall |
| `ry-mall-menu.sql` | MySQL 有效来源（已合并） | system（含业务菜单/字典/客户端；未加入测试记录） |
| `ry-mall-store-workbench-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-mall-store-workbench.sql` | MySQL 有效来源（已合并） | mall |
| `ry-mall.sql` | MySQL 有效来源（已合并） | mall |
| `ry-risk-baseline-strategy-rollback.sql` | rollback | 仅回滚 CREDIT/LOAN 风控基线策略及变量集，不进入任何重建脚本 |
| `ry-risk-baseline-strategy.sql` | MySQL 有效来源（已合并） | risk（既有环境初始化 CREDIT/LOAN 已启用基线策略及冻结变量集；全新初始化已并入三方言重建脚本） |
| `ry-risk-baseline-variable-quality-report.sql` | upgrade-only | 仅补齐存量库基线变量版本缺失的验证报告，可重复执行 |
| `ry-risk-menu.sql` | MySQL 有效来源（已合并） | system（含业务菜单/字典/客户端；未加入测试记录） |
| `ry-risk-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-risk.sql` | MySQL 有效来源（已合并） | risk |
| `ry-workflow.sql` | MySQL 有效来源（已合并） | system（含业务菜单/字典/客户端；未加入测试记录） |
| `ry-risk-enhancement.sql` | MySQL 有效来源（已合并） | risk（风险增强新增表、字段与索引；已并入三方言重建脚本） |
| `ry-credit-enhancement.sql` | MySQL 有效来源（已合并） | credit（信贷增强新增表、字段与索引；已并入三方言重建脚本） |
| `ry-risk-enhancement-rollback.sql` | rollback | 仅撤销风险增强增量，不进入任何重建脚本 |
| `ry-credit-enhancement-rollback.sql` | rollback | 仅撤销信贷增强增量，不进入任何重建脚本 |
| `ry-risk-control-menu.sql` | MySQL 有效来源（已合并） | system（风险增强菜单/字典；已并入三方言重建脚本） |
| `ry-credit-risk-control-menu.sql` | MySQL 有效来源（已合并） | system（信贷增强菜单/字典；已并入三方言重建脚本） |
| `ry-risk-control-menu-rollback.sql` | rollback | 仅撤销风险增强菜单/字典，不进入任何重建脚本 |
| `ry-credit-risk-control-menu-rollback.sql` | rollback | 仅撤销信贷增强菜单/字典，不进入任何重建脚本 |
| `postgres/postgres_ry_risk_enhancement.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | risk（最终结构已并入重建脚本） |
| `postgres/postgres_ry_credit_enhancement.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | credit（最终结构已并入重建脚本） |
| `postgres/postgres_ry_risk_enhancement_rollback.sql` | rollback | 仅撤销 PostgreSQL 风险增强增量，不进入任何重建脚本 |
| `postgres/postgres_ry_credit_enhancement_rollback.sql` | rollback | 仅撤销 PostgreSQL 信贷增强增量，不进入任何重建脚本 |
| `postgres/postgres_ry_risk_control_menu.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | system（风险增强菜单/字典；已并入三方言重建脚本） |
| `postgres/postgres_ry_credit_risk_control_menu.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | system（信贷增强菜单/字典；已并入三方言重建脚本） |
| `postgres/postgres_ry_risk_control_menu_rollback.sql` | rollback | 仅撤销 PostgreSQL 风险增强菜单/字典，不进入任何重建脚本 |
| `postgres/postgres_ry_credit_risk_control_menu_rollback.sql` | rollback | 仅撤销 PostgreSQL 信贷增强菜单/字典，不进入任何重建脚本 |
| `ry-credit-payment-manual-review.sql` | MySQL 有效来源（已合并） | credit（已合并基线） |
| `ry-credit-payment-manual-review-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-credit-payment-mock-switch.sql` | MySQL 有效来源（已合并） | system（已合并基线） |
| `ry-credit-payment-mock-switch-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-credit-versioned-grant.sql` | MySQL 有效来源（已合并） | credit（已合并基线） |
| `ry-credit-versioned-grant-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-credit-versioned-expiry-repair.sql` | MySQL 有效来源（已合并） | credit（已合并基线） |
| `ry-mall-online-offline-purchase.sql` | MySQL 有效来源（已合并） | mall（已合并基线） |
| `ry-mall-online-offline-purchase-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `ry-mall-store-employee-admin.sql` | MySQL 有效来源（已合并） | mall/system（已合并基线） |
| `postgres/postgres_ry_credit_versioned_grant.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | credit（最终结构已并入重建脚本） |
| `postgres/postgres_ry_credit_versioned_grant_rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `postgres/ry-mall-online-offline-purchase.sql` | PostgreSQL 方言参考（已被最终重建脚本整合） | mall（最终结构已并入重建脚本） |
| `postgres/ry-mall-online-offline-purchase-rollback.sql` | rollback | 仅历史回滚材料，不进入任何重建脚本 |
| `update/update_6.0.0-6.1.0.sql` | upgrade-only | 仅适用于从 6.0.0 存量库升级；全新初始化已使用当前基线 |

说明：

- MySQL 侧来源以最终结构合并模型为准；已存在于基线的增量字段（如 `ry-credit-status-audit.sql`）不会重复执行。
- PostgreSQL/Oracle 旧脚本作为方言兼容参考与历史资产保留；最终重建脚本以统一模型生成，补齐缺失业务结构。
- `ry-credit-intake-migration.sql` 是存量宽表数据迁移，不是新库初始化步骤，也不参与 10 条测试数据契约。
- 原本地配置中的逻辑库名 `ry-cloud`/`ry-credit`/`ry-mall`/`ry-risk` 实际对应运行库名见主 README。
