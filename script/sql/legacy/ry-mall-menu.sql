-- ----------------------------
-- FolyPay-Plus 商城系统初始化(系统库部分)
-- 目标库: ry-cloud (菜单/字典/客户端属 system 主库, 在 ry-cloud 执行)
-- 业务表脚本见 ry-mall.sql (目标库 ry-mall), 两个脚本需分别在不同库执行
-- 编号段: 菜单 1762500.., 字典类型 1762600.., 字典数据 1762700.., 客户端 1762800..
-- ----------------------------

-- ----------------------------
-- 1、商城管理菜单及按钮权限
-- ----------------------------
insert into sys_menu values (1762500000000000001, '商城管理', 0, 2, 'mall', null, '', 'N', 'Y', 'M', '0', '0', '', 'shopping', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '商城管理目录');

insert into sys_menu values (1762500000000000010, '商品分类', 1762500000000000001, 1, 'category', 'mall/category/index', '', 'N', 'N', 'C', '0', '0', 'mall:category:list', 'tree-table', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000011, '分类查询', 1762500000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:category:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000012, '分类新增', 1762500000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:category:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000013, '分类修改', 1762500000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:category:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000014, '分类删除', 1762500000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:category:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');

insert into sys_menu values (1762500000000000020, '商品', 1762500000000000001, 2, 'goods', 'mall/goods/index', '', 'N', 'N', 'C', '0', '0', 'mall:goods:list', 'list', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000021, '商品查询', 1762500000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:goods:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000022, '商品新增', 1762500000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:goods:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000023, '商品修改', 1762500000000000020, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:goods:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000024, '商品删除', 1762500000000000020, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:goods:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');

insert into sys_menu values (1762500000000000030, '轮播图', 1762500000000000001, 3, 'banner', 'mall/banner/index', '', 'N', 'N', 'C', '0', '0', 'mall:banner:list', 'form', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000031, '轮播图查询', 1762500000000000030, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:banner:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000032, '轮播图新增', 1762500000000000030, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:banner:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000033, '轮播图修改', 1762500000000000030, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:banner:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000034, '轮播图删除', 1762500000000000030, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:banner:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');

insert into sys_menu values (1762500000000000040, '促销活动', 1762500000000000001, 4, 'promotion', 'mall/promotion/index', '', 'N', 'N', 'C', '0', '0', 'mall:promotion:list', 'star', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000041, '促销活动查询', 1762500000000000040, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:promotion:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000042, '促销活动新增', 1762500000000000040, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:promotion:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000043, '促销活动修改', 1762500000000000040, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:promotion:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000044, '促销活动删除', 1762500000000000040, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:promotion:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');

insert into sys_menu values (1762500000000000050, '门店', 1762500000000000001, 5, 'store', 'mall/store/index', '', 'N', 'N', 'C', '0', '0', 'mall:store:list', 'company', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000051, '门店查询', 1762500000000000050, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000052, '门店新增', 1762500000000000050, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000053, '门店修改', 1762500000000000050, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000054, '门店删除', 1762500000000000050, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');

insert into sys_menu values (1762500000000000060, '订单', 1762500000000000001, 6, 'order', 'mall/order/index', '', 'N', 'N', 'C', '0', '0', 'mall:order:list', 'money', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000061, '订单查询', 1762500000000000060, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:order:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000062, '订单完成', 1762500000000000060, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:order:complete', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');
insert into sys_menu values (1762500000000000063, '订单取消', 1762500000000000060, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:order:cancel', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '');

-- ----------------------------
-- 2、商城字典
-- ----------------------------
insert into sys_dict_type values (1762600000000000001, '商城启停状态', 'mall_enable_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '商城分类/轮播图/促销活动/门店启停状态列表');
insert into sys_dict_data values (1762700000000000001, 1, '启用', 'ENABLE', 'mall_enable_status', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '启用');
insert into sys_dict_data values (1762700000000000002, 2, '停用', 'DISABLE', 'mall_enable_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '停用');

insert into sys_dict_type values (1762600000000000002, '商品上架状态', 'mall_goods_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '商城商品上架状态列表');
insert into sys_dict_data values (1762700000000000003, 1, '上架', 'ON_SHELF', 'mall_goods_status', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '上架');
insert into sys_dict_data values (1762700000000000004, 2, '下架', 'OFF_SHELF', 'mall_goods_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '下架');

insert into sys_dict_type values (1762600000000000003, '订单状态', 'mall_order_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '商城订单状态列表');
insert into sys_dict_data values (1762700000000000005, 1, '待付款', 'UNPAID', 'mall_order_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '待付款(客户已下单,待到店付款取货)');
insert into sys_dict_data values (1762700000000000006, 2, '已完成', 'COMPLETED', 'mall_order_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已完成(客户已到店付款取货)');
insert into sys_dict_data values (1762700000000000007, 3, '已取消', 'CANCELLED', 'mall_order_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已取消');

insert into sys_dict_type values (1762600000000000004, '订单支付方式', 'mall_pay_type', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '商城订单支付方式列表');
insert into sys_dict_data values (1762700000000000008, 1, '到店付款', 'CASH_ON_PICKUP', 'mall_pay_type', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '到店自提时以现金付款');

insert into sys_dict_type values (1762600000000000005, '轮播图点击动作', 'mall_banner_target_type', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '商城轮播图点击动作列表');
insert into sys_dict_data values (1762700000000000009, 1, '无动作', 'NONE', 'mall_banner_target_type', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '无动作');
insert into sys_dict_data values (1762700000000000010, 2, '商品详情', 'GOODS', 'mall_banner_target_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '跳转商品详情');
insert into sys_dict_data values (1762700000000000011, 3, '促销活动', 'PROMOTION', 'mall_banner_target_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '跳转促销活动');
insert into sys_dict_data values (1762700000000000012, 4, '外部地址', 'URL', 'mall_banner_target_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '跳转外部地址');

-- ----------------------------
-- 3、商城对客客户端(支持密码与短信登录)
-- 接口加密所需的前后端密钥沿用默认配置; client_id 供商城页面请求头 clientid 使用
-- ----------------------------
insert into sys_client values (1762800000000000001, 'a7c3f9e1b2d4468f9a0c5e7d3b1f2a64', 'mall', 'mall123', 'password,sms', 'h5', null, null, 1800, 604800, 0, 0, 1761000000000000103, 1761100000000000001, sysdate(), 1761100000000000001, sysdate());

-- ----------------------------
-- 4、系统用户表手机号列加长(原 11 位无法保存带 +52 国家码的墨西哥手机号)
-- ----------------------------
alter table sys_user modify column phone_number varchar(20) default '' comment '手机号码';
