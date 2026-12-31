-- add-postloan-strategy-admin: 贷后策略后管菜单、按钮权限和字典（MySQL）
-- 目标库: polypay_plus_system；不默认授予任何普通业务角色。
-- 修正历史脚本造成的半成品：176350 段与信贷产品风险配置冲突，176352 段与信贷字典冲突。
-- 只迁移/清理 perms 和 dict_type 能精确确认属于贷后策略的旧记录，不触碰信贷数据。
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT role_id, 1763600000000000001 FROM sys_role_menu WHERE menu_id = 1763500000000000001;
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT role_id, 1763600000000000016 FROM sys_role_menu WHERE menu_id = 1763500000000000016;
DELETE FROM sys_role_menu WHERE menu_id IN (1763500000000000001, 1763500000000000016);
DELETE FROM sys_menu
 WHERE (menu_id = 1763500000000000001 AND perms = 'risk:postloan:list')
    OR (menu_id = 1763500000000000016 AND perms = 'risk:postloan:observation');
DELETE FROM sys_dict_data
 WHERE dict_type = 'risk_postloan_action'
   AND dict_code IN (1763520000000000034, 1763520000000000035, 1763520000000000036, 1763520000000000037);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) VALUES
 (1763600000000000001, '贷后策略', 1762900000000000001, 13, 'postloan-strategy', 'risk/postloan-strategy/index', '', 'N', 'N', 'C', '0', '0', 'risk:postloan:list', 'operation', '', '', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, '贷后策略结构化配置、试算、发布和观察'),
 (1763600000000000011, '贷后策略查询', 1763600000000000001, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:postloan:query', '#', '', '', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763600000000000012, '贷后策略新增', 1763600000000000001, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:postloan:add', '#', '', '', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763600000000000013, '贷后策略审批', 1763600000000000001, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:postloan:approve', '#', '', '', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763600000000000014, '贷后策略发布', 1763600000000000001, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:postloan:publish', '#', '', '', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763600000000000015, '贷后策略回滚', 1763600000000000001, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:postloan:rollback', '#', '', '', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763600000000000016, '贷后策略观察', 1763600000000000001, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:postloan:observation', '#', '', '', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, '')
ON DUPLICATE KEY UPDATE menu_id = menu_id;

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES
 (1763610000000000001, '贷后策略状态', 'risk_postloan_status', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, '贷后策略版本状态'),
 (1763610000000000002, '贷后策略模式', 'risk_postloan_mode', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, '冠军、影子、灰度'),
 (1763610000000000003, '贷后风险等级', 'risk_postloan_level', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, 'LOW/MEDIUM/HIGH/CRITICAL'),
 (1763610000000000004, '贷后策略动作', 'risk_postloan_action', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, '系统支持的动作类型')
ON DUPLICATE KEY UPDATE dict_id = dict_id;

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES
 (1763620000000000001, 1, '待审批', 'PENDING_APPROVAL', 'risk_postloan_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000002, 2, '已批准', 'APPROVED', 'risk_postloan_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000003, 3, '已发布', 'PUBLISHED', 'risk_postloan_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000004, 4, '已暂停', 'PAUSED', 'risk_postloan_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000005, 5, '已停止', 'STOPPED', 'risk_postloan_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000006, 6, '已归档', 'ARCHIVED', 'risk_postloan_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000007, 7, '已回滚', 'ROLLED_BACK', 'risk_postloan_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000008, 8, '已驳回', 'REJECTED', 'risk_postloan_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000011, 1, '冠军', 'CHAMPION', 'risk_postloan_mode', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000012, 2, '影子', 'SHADOW', 'risk_postloan_mode', '', 'info', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000013, 3, '灰度', 'GRAY', 'risk_postloan_mode', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000021, 1, '低', 'LOW', 'risk_postloan_level', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000022, 2, '中', 'MEDIUM', 'risk_postloan_level', '', 'info', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000023, 3, '高', 'HIGH', 'risk_postloan_level', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000024, 4, '严重', 'CRITICAL', 'risk_postloan_level', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000031, 1, '观察', 'OBSERVE', 'risk_postloan_action', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000032, 2, '人工核查', 'MANUAL_CHECK', 'risk_postloan_action', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000033, 3, '提高额度', 'INCREASE_LIMIT', 'risk_postloan_action', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000034, 4, '降低额度', 'REDUCE_LIMIT', 'risk_postloan_action', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000035, 5, '冻结额度', 'FREEZE', 'risk_postloan_action', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000036, 6, '解冻额度', 'UNFREEZE', 'risk_postloan_action', '', 'success', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, ''),
 (1763620000000000037, 7, '催收建议', 'COLLECTION', 'risk_postloan_action', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, NOW(), NULL, NULL, '')
ON DUPLICATE KEY UPDATE dict_code = dict_code;
