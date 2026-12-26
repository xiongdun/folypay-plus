-- ----------------------------
-- FolyPay-Plus 信贷风控增强：产品风险配置、加验管理与催收分案菜单权限与字典（MySQL）
-- 目标库: polypay_plus_system（逻辑 ry-cloud），不在 ry-credit 业务库执行
-- 编号段: 菜单 1763500000000000001..999、字典类型 1763510000000000001..999、字典数据 1763520000000000001..999
-- 幂等: 固定主键 + on duplicate key update，不覆盖人工调整
-- 默认不向任何角色授权；回滚见 ry-credit-risk-control-menu-rollback.sql
-- ----------------------------

-- 1、产品风险配置
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000010, '产品风险配置', 1763300000000000001, 11, 'product-risk', 'credit/product-risk/index', '', 'N', 'N', 'C', '0', '0', 'credit:product-risk:list', 'goods', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '产品风险定价区间、额度期限首付与自动生效版本') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000011, '配置查询', 1763500000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product-risk:query', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000012, '新增版本', 1763500000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product-risk:add', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000013, '修改变更', 1763500000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product-risk:edit', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000014, '配置审批', 1763500000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product-risk:approve', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '提交人与审批人岗位分离') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000015, '生效回滚', 1763500000000000010, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product-risk:activate', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '只影响新申请，不改历史合同') on duplicate key update menu_id = menu_id;

-- 2、加验管理
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000020, '加验管理', 1763300000000000001, 12, 'verification', 'credit/verification/index', '', 'N', 'N', 'C', '0', '0', 'credit:verification:list', 'peoples', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '风险触发的身份加验、结果与尝试控制') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000021, '加验查询', 1763500000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:verification:query', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000022, '发起加验', 1763500000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:verification:start', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '按决策要求的加验类型与次数发起') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000023, '加验复核', 1763500000000000020, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:verification:review', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '边界结果人工复核') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000024, '取消加验', 1763500000000000020, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:verification:cancel', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;

-- 3、催收分案按钮（挂载到既有催收管理页面）
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000031, '分案策略配置', 1763300000000000080, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:strategy', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '按产品、逾期阶段、地区与行为评分配置版本化分案策略') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000032, '案件重分配', 1763300000000000080, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:reassign', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '容量上限与队列重分配') on duplicate key update menu_id = menu_id;
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000033, '还款承诺维护', 1763300000000000080, 8, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:promise', '#', '', '', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '承诺日期、金额与履约状态') on duplicate key update menu_id = menu_id;

-- 4、字典
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763510000000000001, '产品风险配置状态', 'credit_product_risk_config_status', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '产品风险配置版本状态') on duplicate key update dict_id = dict_id;
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763510000000000002, '加验类型', 'credit_verification_type', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '风险触发的身份加验类型') on duplicate key update dict_id = dict_id;
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763510000000000003, '加验状态', 'credit_verification_status', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '加验单状态') on duplicate key update dict_id = dict_id;
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763510000000000004, '催收分案状态', 'credit_collection_assign_status', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '催收案件与分派状态') on duplicate key update dict_id = dict_id;
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763510000000000005, '催收承诺状态', 'credit_collection_promise_status', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '还款承诺履约状态') on duplicate key update dict_id = dict_id;
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763510000000000006, '处置回执状态', 'credit_action_receipt_status', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '信贷处置动作执行回执状态') on duplicate key update dict_id = dict_id;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000001, 1, '草稿', 'DRAFT', 'credit_product_risk_config_status', '', 'info', 'Y', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '草稿') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000002, 2, '待审批', 'PENDING_APPROVAL', 'credit_product_risk_config_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '待审批') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000003, 3, '已批准', 'APPROVED', 'credit_product_risk_config_status', '', 'primary', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已批准') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000004, 4, '生效中', 'ACTIVE', 'credit_product_risk_config_status', '', 'success', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '生效中') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000005, 5, '已拒绝', 'REJECTED', 'credit_product_risk_config_status', '', 'danger', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已拒绝') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000006, 6, '已回滚', 'ROLLED_BACK', 'credit_product_risk_config_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已回滚') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000007, 1, '证件识别', 'OCR', 'credit_verification_type', '', 'info', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '证件识别') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000008, 2, '活体检测', 'LIVENESS', 'credit_verification_type', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '活体检测') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000009, 3, '人脸比对', 'FACE_MATCH', 'credit_verification_type', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '人脸比对') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000010, 4, '设备绑定', 'DEVICE_BIND', 'credit_verification_type', '', 'info', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '设备绑定') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000011, 5, '人工复核', 'MANUAL_REVIEW', 'credit_verification_type', '', 'primary', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '人工复核') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000012, 1, '待发起', 'PENDING', 'credit_verification_status', '', 'info', 'Y', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '待发起') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000013, 2, '已发送', 'SENT', 'credit_verification_status', '', 'primary', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已发送') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000014, 3, '已通过', 'PASSED', 'credit_verification_status', '', 'success', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已通过') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000015, 4, '未通过', 'FAILED', 'credit_verification_status', '', 'danger', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '未通过') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000016, 5, '已过期', 'EXPIRED', 'credit_verification_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已过期') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000017, 6, '已取消', 'CANCELLED', 'credit_verification_status', '', 'info', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已取消') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000018, 7, '待人工', 'MANUAL_REVIEW', 'credit_verification_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '待人工') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000019, 1, '新建', 'NEW', 'credit_collection_assign_status', '', 'info', 'Y', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '新建') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000020, 2, '已分派', 'ASSIGNED', 'credit_collection_assign_status', '', 'primary', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已分派') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000021, 3, '跟进中', 'IN_PROGRESS', 'credit_collection_assign_status', '', 'primary', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '跟进中') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000022, 4, '已承诺', 'PROMISED', 'credit_collection_assign_status', '', 'success', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已承诺') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000023, 5, '已结案', 'CLOSED', 'credit_collection_assign_status', '', 'info', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已结案') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000024, 6, '已重分配', 'REASSIGNED', 'credit_collection_assign_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已重分配') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000025, 1, '履约中', 'ACTIVE', 'credit_collection_promise_status', '', 'primary', 'Y', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '履约中') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000026, 2, '已履约', 'KEPT', 'credit_collection_promise_status', '', 'success', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已履约') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000027, 3, '已违约', 'BROKEN', 'credit_collection_promise_status', '', 'danger', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已违约') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000028, 4, '已取消', 'CANCELLED', 'credit_collection_promise_status', '', 'info', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已取消') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000029, 1, '待执行', 'PENDING', 'credit_action_receipt_status', '', 'info', 'Y', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '待执行') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000030, 2, '已生效', 'APPLIED', 'credit_action_receipt_status', '', 'success', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已生效') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000031, 3, '部分生效', 'PARTIAL', 'credit_action_receipt_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '部分生效') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000032, 4, '已拒绝', 'REJECTED', 'credit_action_receipt_status', '', 'danger', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '已拒绝') on duplicate key update dict_code = dict_code;
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000033, 5, '转人工', 'MANUAL', 'credit_action_receipt_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, sysdate(), null, null, '转人工') on duplicate key update dict_code = dict_code;
