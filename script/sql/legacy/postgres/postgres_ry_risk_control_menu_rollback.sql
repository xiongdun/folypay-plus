-- ----------------------------
-- 撤销信贷风控增强风险侧菜单、按钮权限与新增字典
-- 只撤销权限配置；保留风险决策、特征、名单证据与策略审计数据
-- ----------------------------
delete from sys_role_menu where menu_id between 1763400000000000001 and 1763400000000000999;
delete from sys_menu where menu_id between 1763400000000000001 and 1763400000000000999;
delete from sys_dict_data where dict_code between 1763420000000000001 and 1763420000000000999;
delete from sys_dict_type where dict_id between 1763410000000000001 and 1763410000000000999;
