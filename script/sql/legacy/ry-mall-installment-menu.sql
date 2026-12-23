-- ============================================================
-- 商城分期联动 系统库增量脚本(MySQL)
-- 范围: OpenSpec mall-installment-linkage；支付方式字典新增「分期」
-- 目标库: ry-cloud (字典属 system 主库)
-- ============================================================

insert into sys_dict_data values (1762700000000000009, 2, '分期', 'INSTALLMENT', 'mall_pay_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '分期支付(授信后按计划分期还款)');

insert into sys_dict_data values (1762700000000000020, 4, '待授信', 'PENDING_CREDIT', 'mall_order_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '分期订单等待授信结果');
insert into sys_dict_data values (1762700000000000021, 5, '已授信/待交付', 'CREDIT_APPROVED', 'mall_order_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '授信通过,等待门店交付');
insert into sys_dict_data values (1762700000000000022, 6, '放款处理中', 'DISBURSING', 'mall_order_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已交付,用信或放款处理中');
insert into sys_dict_data values (1762700000000000023, 7, '用信已拒绝', 'LOAN_REJECTED', 'mall_order_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '交付后用信最终拒绝,不自动回补库存');
insert into sys_dict_data values (1762700000000000024, 8, '还款中', 'REPAYING', 'mall_order_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '最终放款成功,借据还款中');
insert into sys_dict_data values (1762700000000000025, 9, '授信已拒绝', 'CREDIT_REJECTED', 'mall_order_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '授信最终拒绝,可取消并回补库存');
