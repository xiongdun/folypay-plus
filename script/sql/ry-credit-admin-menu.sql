-- ----------------------------
-- FolyPay-Plus 信贷运营管理端菜单、按钮权限与必要字典 MySQL 版
-- 目标库: ry-cloud（system 主库），不在 folypay-credit 业务库执行
-- 编号段: 菜单 1763300000000000001..999、字典类型 1763310000000000001..999、字典数据 1763320000000000001..999
-- 幂等: 固定主键 + on duplicate key update；不覆盖人工调整
-- 灰度: 默认不向任何角色授予命令权限；先给测试只读角色挂载各页面 list/query 菜单，再按领域开放按钮
-- 回滚: 执行 ry-credit-admin-menu-rollback.sql（只撤销菜单/按钮授权，不删除业务审计数据）
-- ----------------------------

-- 1. 信贷运营目录
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
values (1763300000000000001, '信贷运营', 0, 7, 'credit', null, '', 'N', 'Y', 'M', '0', '0', '', 'money', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '信贷管理运营工作区')
on duplicate key update menu_id = menu_id;

-- 2. 产品管理
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
values (1763300000000000010, '产品管理', 1763300000000000001, 1, 'product', 'credit/product/index', '', 'N', 'N', 'C', '0', '0', 'credit:product:list', 'goods', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '信贷产品配置与版本生命周期')
on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763300000000000011, '产品查询', 1763300000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product:query', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000012, '产品新增', 1763300000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product:add', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000013, '产品编辑', 1763300000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product:edit', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '含草稿编辑、上架、下架'),
 (1763300000000000014, '产品归档', 1763300000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product:archive', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '归档不影响历史合同、借据和审计') on duplicate key update menu_id = menu_id;

-- 3. 客户运营
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
values (1763300000000000020, '客户运营', 1763300000000000001, 2, 'customer', 'credit/customer/index', '', 'N', 'N', 'C', '0', '0', 'credit:customer:list', 'peoples', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '自然人主档与各次申请快照')
on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763300000000000021, '客户查询', 1763300000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:customer:query', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '默认脱敏视图'),
 (1763300000000000022, '客户敏感详情', 1763300000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:customer:sensitive', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '独立授权原始证件、账号与影像URL，访问留痕') on duplicate key update menu_id = menu_id;

-- 4. 进件运营
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
values (1763300000000000030, '进件运营', 1763300000000000001, 3, 'intake', 'credit/intake/index', '', 'N', 'N', 'C', '0', '0', 'credit:intake:list', 'documentation', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '进件报文摘要、双状态、授权及恢复')
on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763300000000000031, '进件查询', 1763300000000000030, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:intake:query', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '仅摘要，不含完整原始报文'),
 (1763300000000000032, '原始报文查看', 1763300000000000030, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:intake:raw', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '敏感原始报文独立授权并记录访问审计'),
 (1763300000000000033, '进件恢复', 1763300000000000030, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:intake:recover', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '按原申请、原请求号恢复，不新建申请') on duplicate key update menu_id = menu_id;

-- 5. 授信运营
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
values (1763300000000000040, '授信运营', 1763300000000000001, 4, 'grant', 'credit/grant/index', '', 'N', 'N', 'C', '0', '0', 'credit:grant:apply:list', 'table', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '授信双状态、风险摘要、合同与审批')
on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763300000000000041, '授信查询', 1763300000000000040, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:apply:query', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000042, '授信审批', 1763300000000000040, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:apply:approve', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '通过、拒绝、补件或转人工'),
 (1763300000000000043, '人工推翻申请', 1763300000000000040, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:apply:override:request', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '调整风险建议额度、期限或利率时发起双人复核'),
 (1763300000000000044, '人工推翻复核', 1763300000000000040, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:apply:override:review', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '复核人与申请人必须不同') on duplicate key update menu_id = menu_id;

-- 6. 额度管理
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
values (1763300000000000050, '额度管理', 1763300000000000001, 5, 'line', 'credit/line/index', '', 'N', 'N', 'C', '0', '0', 'credit:grant:line:list', 'chart', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '额度账户、快照、变动流水与命令')
on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763300000000000051, '额度查询', 1763300000000000050, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:query', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000052, '额度调整申请', 1763300000000000050, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:adjust:request', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '发起双人复核，未复核不改变账务'),
 (1763300000000000053, '额度调整复核', 1763300000000000050, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:adjust:review', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '复核人与申请人必须不同，批准后才产生额度流水'),
 (1763300000000000054, '额度冻结', 1763300000000000050, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:freeze', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000055, '额度解冻', 1763300000000000050, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:unfreeze', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;

-- 7. 用信管理
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
values (1763300000000000060, '用信管理', 1763300000000000001, 6, 'loan', 'credit/loan/index', '', 'N', 'N', 'C', '0', '0', 'credit:loan:apply:list', 'form', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '用信申请、借据、放款交易与关联摘要')
on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763300000000000061, '用信查询', 1763300000000000060, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:loan:apply:query', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000062, '用信审批', 1763300000000000060, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:loan:apply:approve', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000063, '放款', 1763300000000000060, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:loan:apply:disburse', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '审批通过后按原领域交易创建放款，无强制成功') on duplicate key update menu_id = menu_id;

-- 8. 还款管理
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
values (1763300000000000070, '还款管理', 1763300000000000001, 7, 'repayment', 'credit/repayment/index', '', 'N', 'N', 'C', '0', '0', 'credit:repay:apply:list', 'money', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '还款计划、申请、扣款、核销与支付流水')
on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763300000000000071, '还款申请查询', 1763300000000000070, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:apply:query', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000072, '还款计划查询', 1763300000000000070, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:schedule:list', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000073, '还款流水查询', 1763300000000000070, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:record:list', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000075, '还款扣款', 1763300000000000070, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:apply:deduct', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000076, '还款核销恢复', 1763300000000000070, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:apply:verify', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '仅核销未核销/可恢复申请，不提供强制平账') on duplicate key update menu_id = menu_id;

-- 9. 催收管理
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
values (1763300000000000080, '催收管理', 1763300000000000001, 8, 'collection', 'credit/collection/index', '', 'N', 'N', 'C', '0', '0', 'credit:collection:list', 'message', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '逾期队列、领取、跟进记录与附件时间线')
on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763300000000000081, '催收查询', 1763300000000000080, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:query', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000082, '案件领取', 1763300000000000080, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:claim', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '并发领取只有一个有效结果'),
 (1763300000000000083, '催收登记', 1763300000000000080, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:add', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '仅追加记录，不表示供应商发送成功'),
 (1763300000000000084, '催收附件', 1763300000000000080, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:attachment', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '受控附件读取独立授权并记录访问审计'),
 (1763300000000000085, '催收分派', 1763300000000000080, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:assign', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '主管按版本条件分派负责人') on duplicate key update menu_id = menu_id;

-- 10. 审计中心
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
values (1763300000000000090, '审计中心', 1763300000000000001, 9, 'audit', 'credit/audit/index', '', 'N', 'N', 'C', '0', '0', 'credit:audit:trace', 'documentation', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '获客授信与贷后全链路审计时间线')
on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763300000000000091, '风险证据查看', 1763300000000000090, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:audit:evidence', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '敏感证据独立授权，访问记录审计') on duplicate key update menu_id = menu_id;

-- 11. 支付运营（复用 payment/order 与 payment/recon 后端能力）
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
values (1763300000000000100, '支付运营', 1763300000000000001, 10, 'payment', 'credit/payment/index', '', 'N', 'N', 'C', '0', '0', 'credit:payment:order:list', 'money', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '支付订单、原交易恢复、对账差异与人工复核')
on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763300000000000101, '支付订单查询', 1763300000000000100, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:order:query', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000102, '支付查单恢复', 1763300000000000100, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:order:recover', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '仅按原交易查询，不重发资金请求'),
 (1763300000000000103, '支付指令刷新', 1763300000000000100, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:order:instruction', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000104, '本地联动重试', 1763300000000000100, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:order:retry-posting', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '只重试渠道已确认成功交易的本地核销联动'),
 (1763300000000000105, '对账查询', 1763300000000000100, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:list', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000106, '发起对账', 1763300000000000100, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:run', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000107, '差异人工核对', 1763300000000000100, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:review', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '只记录核对结论，不强制修改金额或状态'),
 (1763300000000000108, '差异恢复申请', 1763300000000000100, 8, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:recovery:request', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, ''),
 (1763300000000000109, '差异恢复复核', 1763300000000000100, 9, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:recovery:approve', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '申请人与复核人必须不同') on duplicate key update menu_id = menu_id;

-- ----------------------------
-- 12. 必要字典（页面状态/来源；已有信贷字典继续复用）
-- ----------------------------
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763310000000000001, '进件恢复状态', 'credit_intake_recovery_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '进件风险处理技术失败时的恢复入口状态'),
 (1763310000000000002, '催收案件状态', 'credit_collection_case_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '催收领取案件状态'),
 (1763310000000000003, '管理复核状态', 'credit_admin_review_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '高风险命令双人复核状态'),
 (1763310000000000004, '审计事件来源', 'credit_audit_source', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '审计时间线事件真实来源')
on duplicate key update dict_id = dict_id;

insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763320000000000001, 1, '无需恢复', 'NONE', 'credit_intake_recovery_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000002, 2, '可恢复', 'RECOVERABLE', 'credit_intake_recovery_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '技术失败但业务申请仍在途'),
 (1763320000000000003, 3, '恢复中', 'RECOVERING', 'credit_intake_recovery_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000004, 4, '已恢复', 'RECOVERED', 'credit_intake_recovery_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已取得真实结果并回写'),
 (1763320000000000005, 5, '人工核对', 'MANUAL', 'credit_intake_recovery_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '死信或不可自动恢复，需核查原请求'),
 (1763320000000000006, 1, '待领取', 'OPEN', 'credit_collection_case_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000007, 2, '已领取', 'ASSIGNED', 'credit_collection_case_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000008, 3, '已关闭', 'CLOSED', 'credit_collection_case_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '逾期解除后保留历史'),
 (1763320000000000009, 1, '待复核', 'PENDING', 'credit_admin_review_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000010, 2, '已批准', 'APPROVED', 'credit_admin_review_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000011, 3, '已拒绝', 'REJECTED', 'credit_admin_review_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000012, 4, '已执行', 'EXECUTED', 'credit_admin_review_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '同意后由原领域事务执行并记录回执'),
 (1763320000000000013, 5, '执行失败', 'FAILED', 'credit_admin_review_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000014, 1, '节点编排', 'NODE', 'credit_audit_source', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000015, 2, '人工审批', 'APPROVAL', 'credit_audit_source', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000016, 3, '状态变更', 'STATUS', 'credit_audit_source', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000017, 4, '额度流水', 'LINE', 'credit_audit_source', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000018, 5, '支付交易', 'PAYMENT', 'credit_audit_source', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000019, 6, '核销恢复', 'WRITE_OFF', 'credit_audit_source', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000020, 7, '催收', 'COLLECTION', 'credit_audit_source', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000021, 8, '风险记录', 'RISK', 'credit_audit_source', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000022, 9, '授信合同', 'CONTRACT', 'credit_audit_source', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, ''),
 (1763320000000000023, 10, '人工/补偿', 'MANUAL', 'credit_audit_source', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update dict_code = dict_code;
