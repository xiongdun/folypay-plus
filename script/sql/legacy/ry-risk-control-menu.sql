-- ----------------------------
-- FolyPay-Plus 信贷风控增强：反欺诈、名单证据、运营看板/回放、样本标签、模型监控菜单权限与字典（MySQL）
-- 目标库: polypay_plus_system（逻辑 ry-cloud），不在 ry-risk 业务库执行
-- 编号段: 菜单 1763400000000000001..999、字典类型 1763410000000000001..999、字典数据 1763420000000000001..999
-- 幂等: 固定主键 + on duplicate key update，不覆盖人工调整
-- 默认不向任何角色授权；回滚见 ry-risk-control-menu-rollback.sql
-- ----------------------------

-- 1、反欺诈
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000010, '反欺诈', 1762900000000000001, 8, 'fraud', 'risk/fraud/index', '', 'N', 'N', 'C', '0', '0', 'risk:fraud:list', 'security', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '风险欺诈剧本、设备指纹、行为事件与关系网络证据') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000011, '反欺诈查询', 1763400000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:fraud:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000012, '剧本配置', 1763400000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:fraud:config', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '欺诈剧本与策略发布需审批') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000013, '反欺诈证据', 1763400000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:fraud:evidence', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '设备与行为证据脱敏查看') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000014, '案件处置', 1763400000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:fraud:review', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '反欺诈人工复核与处置') on duplicate key update menu_id = menu_id;

-- 2、名单证据
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000020, '名单证据', 1762900000000000001, 9, 'blacklist', 'risk/blacklist/index', '', 'N', 'N', 'C', '0', '0', 'risk:blacklist:list', 'list', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '证据化名单事实、评分、分级与申诉纠正') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000021, '名单证据查询', 1763400000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:blacklist:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000022, '名单导入', 1763400000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:blacklist:import', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000023, '名单评分', 1763400000000000020, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:blacklist:score', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '按评分版本生成分级明细') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000024, '永久项审批', 1763400000000000020, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:blacklist:approve', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '永久名单新增与纠正双人审批') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000025, '申诉纠正', 1763400000000000020, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:blacklist:appeal', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '名单误判纠正保留证据') on duplicate key update menu_id = menu_id;

-- 3、运营看板与回放
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000030, '运营看板', 1762900000000000001, 10, 'operations', 'risk/operations/index', '', 'N', 'N', 'C', '0', '0', 'risk:operations:list', 'chart', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '策略运营、实验、影子差异、护栏与回放') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000031, '运营查询', 1763400000000000030, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:operations:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000032, '实验管理', 1763400000000000030, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:operations:experiment', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '冠军挑战者实验与晋级审批') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000033, '护栏回滚', 1763400000000000030, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:operations:guardrail', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '护栏越界暂停灰度与审批回滚') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000034, '回放查询', 1763400000000000030, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:operations:replay', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '按完整证据还原决策') on duplicate key update menu_id = menu_id;

-- 4、样本标签
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000040, '样本标签', 1762900000000000001, 11, 'sample-label', 'risk/sample-label/index', '', 'N', 'N', 'C', '0', '0', 'risk:sample:list', 'documentation', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '模型样本标签、成熟度与灰样本管理') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000041, '样本查询', 1763400000000000040, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:sample:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000042, '标签维护', 1763400000000000040, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:sample:label', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000043, '样本导出', 1763400000000000040, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:sample:export', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '导出前完成时点与敏感校验') on duplicate key update menu_id = menu_id;

-- 5、模型监控
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000050, '模型监控', 1762900000000000001, 12, 'model-monitor', 'risk/model-monitor/index', '', 'N', 'N', 'C', '0', '0', 'risk:monitor:list', 'chart', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '模型 PSI/KS/AUC 与漂移监控') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000051, '监控查询', 1763400000000000050, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:monitor:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000052, '监控告警处理', 1763400000000000050, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:monitor:alert', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000053, '监控配置', 1763400000000000050, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:monitor:config', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '阈值由风控政策确认后配置') on duplicate key update menu_id = menu_id;

-- 6、字典
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763410000000000001, '风险分层处置', 'risk_disposition', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '分层风险处置编码') on duplicate key update dict_id = dict_id;
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763410000000000002, '风险决策域', 'risk_decision_domain', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '风险决策所属业务域') on duplicate key update dict_id = dict_id;
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763410000000000003, '欺诈剧本类型', 'risk_fraud_script', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '反欺诈剧本分类') on duplicate key update dict_id = dict_id;
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763410000000000004, '名单证据等级', 'risk_blacklist_level', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '名单证据化评分等级') on duplicate key update dict_id = dict_id;
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763410000000000005, '名单生命周期', 'risk_blacklist_lifecycle', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '名单分级及生命周期状态') on duplicate key update dict_id = dict_id;
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763410000000000006, '样本标签状态', 'risk_sample_label_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '模型样本成熟度与有效性状态') on duplicate key update dict_id = dict_id;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000001, 1, '通过', 'PASS', 'risk_disposition', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '通过') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000002, 2, '拒绝', 'REJECT', 'risk_disposition', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '拒绝') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000003, 3, '人工复审', 'MANUAL', 'risk_disposition', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '人工复审') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000004, 4, '补件', 'SUPPLEMENT', 'risk_disposition', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '补件') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000005, 5, '加验', 'STEP_UP', 'risk_disposition', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '加验') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000006, 6, '降额', 'REDUCE_LIMIT', 'risk_disposition', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '降额') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000007, 7, '低额试放', 'APPROVE_LOW_AMOUNT', 'risk_disposition', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '低额试放') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000008, 8, '缩短期限', 'SHORTEN_TERM', 'risk_disposition', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '缩短期限') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000009, 9, '延迟放款', 'DELAY', 'risk_disposition', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '延迟放款') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000010, 10, '催收', 'DUNNING', 'risk_disposition', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '催收') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000011, 11, '冻结', 'FREEZE', 'risk_disposition', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '冻结') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000012, 12, '观察', 'OBSERVE', 'risk_disposition', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '观察') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000013, 1, '授信', 'CREDIT', 'risk_decision_domain', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '授信') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000014, 2, '用信', 'LOAN', 'risk_decision_domain', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '用信') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000015, 3, '额度调整', 'LIMIT_ADJUST', 'risk_decision_domain', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '额度调整') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000016, 4, '贷后风险', 'POSTLOAN', 'risk_decision_domain', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '贷后风险') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000017, 1, '身份冒用', 'IDENTITY_IMPERSONATION', 'risk_fraud_script', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '身份冒用') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000018, 2, '资料包装', 'DOCUMENT_PACKAGING', 'risk_fraud_script', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '资料包装') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000019, 3, '中介代办', 'AGENCY_PROXY', 'risk_fraud_script', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '中介代办') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000020, 4, '团伙作案', 'GANG', 'risk_fraud_script', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '团伙作案') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000021, 5, '薅取型', 'HARVESTING', 'risk_fraud_script', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '薅取型') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000022, 6, '内外勾结', 'INSIDER_COLLUSION', 'risk_fraud_script', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '内外勾结') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000023, 1, 'A级', 'A', 'risk_blacklist_level', '', 'danger', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, 'A级') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000024, 2, 'B级', 'B', 'risk_blacklist_level', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, 'B级') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000025, 3, 'C级', 'C', 'risk_blacklist_level', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, 'C级') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000026, 4, 'D级', 'D', 'risk_blacklist_level', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, 'D级') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000027, 5, 'E级', 'E', 'risk_blacklist_level', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, 'E级') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000028, 1, '永久名单', 'PERMANENT', 'risk_blacklist_lifecycle', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '永久名单') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000029, 2, '观察名单', 'OBSERVATION', 'risk_blacklist_lifecycle', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '观察名单') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000030, 3, '挑战名单', 'CHALLENGE', 'risk_blacklist_lifecycle', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '挑战名单') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000031, 4, '白名单', 'WHITELIST', 'risk_blacklist_lifecycle', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '白名单') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000032, 5, '已过期', 'EXPIRED', 'risk_blacklist_lifecycle', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已过期') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000033, 1, '未成熟', 'PENDING', 'risk_sample_label_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '未成熟') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000034, 2, '成熟', 'MATURE', 'risk_sample_label_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '成熟') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000035, 3, '灰样本', 'GREY', 'risk_sample_label_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '灰样本') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000036, 4, '失效', 'INVALID', 'risk_sample_label_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '失效') on duplicate key update dict_code = dict_code;
