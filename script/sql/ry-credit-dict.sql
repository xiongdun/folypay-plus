-- ----------------------------
-- FolyPay-Plus 信贷字典初始化
-- 目标库: ry-cloud (字典属 system 主库, 在 ry-cloud 执行)
-- 信贷状态/类型字典, 供 credit 模块各状态字段回显
-- ----------------------------

insert into sys_dict_type values(1762000000000000001, '信贷产品类型', 'credit_product_type', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '信贷产品类型列表');
insert into sys_dict_data values(1762100000000000001, 1, '现金消费贷', 'CASH', 'credit_product_type', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '现金消费贷');
insert into sys_dict_data values(1762100000000000002, 2, '消费分期', 'INSTALLMENT', 'credit_product_type', '', '', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '消费分期');
insert into sys_dict_data values(1762100000000000003, 3, '个人经营贷', 'BUSINESS', 'credit_product_type', '', '', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '个人经营贷');

insert into sys_dict_type values(1762000000000000002, '信贷产品状态', 'credit_product_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '信贷产品状态列表');
insert into sys_dict_data values(1762100000000000004, 1, '草稿', 'DRAFT', 'credit_product_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '草稿');
insert into sys_dict_data values(1762100000000000005, 2, '上架', 'ON_SHELF', 'credit_product_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '上架');
insert into sys_dict_data values(1762100000000000006, 3, '下架', 'OFF_SHELF', 'credit_product_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '下架');
insert into sys_dict_data values(1762100000000000007, 4, '归档', 'ARCHIVED', 'credit_product_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '归档');

insert into sys_dict_type values(1762000000000000003, '信贷流程状态', 'credit_process_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '信贷流程状态列表');
insert into sys_dict_data values(1762100000000000008, 1, '待处理', 'PENDING', 'credit_process_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '待处理');
insert into sys_dict_data values(1762100000000000009, 2, '处理中', 'PROCESSING', 'credit_process_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '处理中');
insert into sys_dict_data values(1762100000000000010, 3, '处理成功', 'SUCCESS', 'credit_process_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '处理成功');
insert into sys_dict_data values(1762100000000000011, 4, '处理失败', 'FAIL', 'credit_process_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '处理失败');
insert into sys_dict_data values(1762100000000000012, 5, '已撤销', 'CANCELED', 'credit_process_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已撤销');

insert into sys_dict_type values(1762000000000000004, '授信业务状态', 'credit_grant_biz_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '授信业务状态列表');
insert into sys_dict_data values(1762100000000000013, 1, '申请中', 'APPLYING', 'credit_grant_biz_status', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '申请中');
insert into sys_dict_data values(1762100000000000014, 2, '已拒绝', 'REJECTED', 'credit_grant_biz_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已拒绝');
insert into sys_dict_data values(1762100000000000015, 3, '已生效', 'EFFECTIVE', 'credit_grant_biz_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已生效');
insert into sys_dict_data values(1762100000000000016, 4, '已到期', 'EXPIRED', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已到期');
insert into sys_dict_data values(1762100000000000017, 5, '已失效', 'INVALID', 'credit_grant_biz_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已失效');

insert into sys_dict_type values(1762000000000000005, '额度状态', 'credit_line_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '额度状态列表');
insert into sys_dict_data values(1762100000000000018, 1, '正常', 'NORMAL', 'credit_line_status', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '正常');
insert into sys_dict_data values(1762100000000000019, 2, '冻结', 'FROZEN', 'credit_line_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '冻结');
insert into sys_dict_data values(1762100000000000020, 3, '到期', 'EXPIRED', 'credit_line_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '到期');
insert into sys_dict_data values(1762100000000000021, 4, '销户', 'CLOSED', 'credit_line_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '销户');

insert into sys_dict_type values(1762000000000000006, '额度变动类型', 'credit_line_change_type', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '额度变动类型列表');
insert into sys_dict_data values(1762100000000000022, 1, '占用', 'OCCUPY', 'credit_line_change_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '占用');
insert into sys_dict_data values(1762100000000000023, 2, '释放', 'RELEASE', 'credit_line_change_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '释放');
insert into sys_dict_data values(1762100000000000024, 3, '调整', 'ADJUST', 'credit_line_change_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '调整');
insert into sys_dict_data values(1762100000000000025, 4, '冻结', 'FREEZE', 'credit_line_change_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '冻结');
insert into sys_dict_data values(1762100000000000026, 5, '解冻', 'UNFREEZE', 'credit_line_change_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '解冻');
insert into sys_dict_data values(1762100000000000027, 6, '到期', 'EXPIRE', 'credit_line_change_type', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '到期');

insert into sys_dict_type values(1762000000000000007, '用信业务状态', 'loan_biz_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '用信业务状态列表');
insert into sys_dict_data values(1762100000000000028, 1, '申请中', 'APPLYING', 'loan_biz_status', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '申请中');
insert into sys_dict_data values(1762100000000000029, 2, '已拒绝', 'REJECTED', 'loan_biz_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已拒绝');
insert into sys_dict_data values(1762100000000000030, 3, '待放款', 'TO_DISBURSE', 'loan_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '待放款');
insert into sys_dict_data values(1762100000000000031, 4, '已放款', 'DISBURSED', 'loan_biz_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已放款');
insert into sys_dict_data values(1762100000000000032, 5, '还款中', 'REPAYING', 'loan_biz_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '还款中');
insert into sys_dict_data values(1762100000000000033, 6, '已结清', 'SETTLED', 'loan_biz_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已结清');
insert into sys_dict_data values(1762100000000000034, 7, '已失效', 'INVALID', 'loan_biz_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已失效');

insert into sys_dict_type values(1762000000000000008, '还款方式', 'repay_method', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '还款方式列表');
insert into sys_dict_data values(1762100000000000035, 1, '等额本息', 'EQUAL_INSTALLMENT', 'repay_method', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '等额本息');
insert into sys_dict_data values(1762100000000000036, 2, '等额本金', 'EQUAL_PRINCIPAL', 'repay_method', '', '', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '等额本金');
insert into sys_dict_data values(1762100000000000037, 3, '先息后本', 'INTEREST_FIRST', 'repay_method', '', '', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '先息后本');
insert into sys_dict_data values(1762100000000000038, 4, '随借随还', 'DAILY', 'repay_method', '', '', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '随借随还');

insert into sys_dict_type values(1762000000000000009, '还款渠道', 'repay_channel', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '还款渠道列表');
insert into sys_dict_data values(1762100000000000039, 1, 'SPEI转账', 'SPEI', 'repay_channel', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, 'SPEI转账');
insert into sys_dict_data values(1762100000000000040, 2, 'OXXO现金', 'OXXO', 'repay_channel', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, 'OXXO现金');
insert into sys_dict_data values(1762100000000000041, 3, '卡扣', 'CARD', 'repay_channel', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '卡扣');
insert into sys_dict_data values(1762100000000000042, 4, '自动扣款', 'DOMICILIACION', 'repay_channel', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '自动扣款');

insert into sys_dict_type values(1762000000000000010, '还款计划状态', 'repay_schedule_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '还款计划状态列表');
insert into sys_dict_data values(1762100000000000043, 1, '未到期', 'NOT_DUE', 'repay_schedule_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '未到期');
insert into sys_dict_data values(1762100000000000044, 2, '待还款', 'DUE', 'repay_schedule_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '待还款');
insert into sys_dict_data values(1762100000000000045, 3, '部分还款', 'PARTIAL', 'repay_schedule_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '部分还款');
insert into sys_dict_data values(1762100000000000046, 4, '已还清', 'PAID', 'repay_schedule_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已还清');
insert into sys_dict_data values(1762100000000000047, 5, '逾期', 'OVERDUE', 'repay_schedule_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '逾期');

insert into sys_dict_type values(1762000000000000011, '还款类型', 'repay_type', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '还款类型列表');
insert into sys_dict_data values(1762100000000000048, 1, '按期还款', 'NORMAL', 'repay_type', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '按期还款');
insert into sys_dict_data values(1762100000000000049, 2, '部分提前', 'PARTIAL', 'repay_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '部分提前');
insert into sys_dict_data values(1762100000000000050, 3, '提前结清', 'EARLY', 'repay_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '提前结清');
insert into sys_dict_data values(1762100000000000051, 4, '逾期还款', 'OVERDUE', 'repay_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '逾期还款');

insert into sys_dict_type values(1762000000000000012, '客户状态', 'customer_biz_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '客户状态列表');
insert into sys_dict_data values(1762100000000000052, 1, '潜在', 'POTENTIAL', 'customer_biz_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '潜在');
insert into sys_dict_data values(1762100000000000053, 2, '正常', 'NORMAL', 'customer_biz_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '正常');
insert into sys_dict_data values(1762100000000000054, 3, '冻结', 'FROZEN', 'customer_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '冻结');
insert into sys_dict_data values(1762100000000000055, 4, '黑名单', 'BLACKLIST', 'customer_biz_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '黑名单');
insert into sys_dict_data values(1762100000000000056, 5, '注销', 'CANCELED', 'customer_biz_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '注销');

insert into sys_dict_type values(1762000000000000013, '催收方式', 'collection_type', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '催收方式列表');
insert into sys_dict_data values(1762100000000000057, 1, '短信', 'SMS', 'collection_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '短信');
insert into sys_dict_data values(1762100000000000058, 2, '电话', 'CALL', 'collection_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '电话');
insert into sys_dict_data values(1762100000000000059, 3, 'WhatsApp', 'WHATSAPP', 'collection_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, 'WhatsApp');
insert into sys_dict_data values(1762100000000000060, 4, '邮件', 'EMAIL', 'collection_type', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '邮件');
insert into sys_dict_data values(1762100000000000061, 5, '外访', 'FIELD', 'collection_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '外访');

insert into sys_dict_type values(1762000000000000014, '授信合同状态', 'credit_contract_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '授信合同状态列表');
insert into sys_dict_data values(1762100000000000062, 1, '生效', 'EFFECTIVE', 'credit_contract_status', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '生效');
insert into sys_dict_data values(1762100000000000063, 2, '到期', 'EXPIRED', 'credit_contract_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '到期');
insert into sys_dict_data values(1762100000000000064, 3, '终止', 'TERMINATED', 'credit_contract_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '终止');
insert into sys_dict_data values(1762100000000000065, 4, '失效', 'INVALID', 'credit_contract_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '失效');

insert into sys_dict_type values(1762000000000000015, '用信合同状态', 'loan_contract_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '用信合同状态列表');
insert into sys_dict_data values(1762100000000000066, 1, '生效', 'EFFECTIVE', 'loan_contract_status', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '生效');
insert into sys_dict_data values(1762100000000000067, 2, '还款中', 'REPAYING', 'loan_contract_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '还款中');
insert into sys_dict_data values(1762100000000000068, 3, '结清', 'SETTLED', 'loan_contract_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '结清');
insert into sys_dict_data values(1762100000000000069, 4, '提前结清', 'EARLY_SETTLED', 'loan_contract_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '提前结清');
insert into sys_dict_data values(1762100000000000070, 5, '逾期', 'OVERDUE', 'loan_contract_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '逾期');
insert into sys_dict_data values(1762100000000000071, 6, '终止', 'TERMINATED', 'loan_contract_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '终止');

