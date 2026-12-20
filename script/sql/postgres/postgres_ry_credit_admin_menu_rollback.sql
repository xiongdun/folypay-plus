-- ----------------------------
-- 撤销信贷运营管理端菜单、按钮权限与新增字典（PostgreSQL）
-- 只撤销权限配置；保留信贷业务、合同、额度、支付、催收及访问审计数据
-- ----------------------------
delete from sys_role_menu where menu_id between 1763300000000000001 and 1763300000000000999;
delete from sys_menu where menu_id between 1763300000000000001 and 1763300000000000999;
delete from sys_dict_data where dict_code between 1763320000000000001 and 1763320000000000999;
delete from sys_dict_type where dict_id between 1763310000000000001 and 1763310000000000999;
