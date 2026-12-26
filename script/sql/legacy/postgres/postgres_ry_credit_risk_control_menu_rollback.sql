-- ----------------------------
-- 撤销信贷风控增强信贷侧菜单、按钮权限与新增字典
-- 只撤销权限配置；保留信贷产品、加验、催收及审计数据
-- ----------------------------
delete from sys_role_menu where menu_id between 1763500000000000001 and 1763500000000000999;
delete from sys_menu where menu_id between 1763500000000000001 and 1763500000000000999;
delete from sys_dict_data where dict_code between 1763520000000000001 and 1763520000000000999;
delete from sys_dict_type where dict_id between 1763510000000000001 and 1763510000000000999;
