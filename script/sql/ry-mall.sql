-- ----------------------------
-- FolyPay-Plus 商城系统（墨西哥市场分期消费电商）
-- 目标库: ry-mall (需先手工建库, 本脚本不含 CREATE DATABASE)
-- 建表标准: 与 ry-cloud.sql 一致 (bigint 主键 + 审计字段 + del_flag + 注释)
-- 金额 decimal(18,2) 为墨西哥比索且含增值税(IVA), 币种 char(3) 默认 MXN
-- 多语言内容按语言分列(_es 西班牙语必填 / _zh 中文 / _en 英文), 缺失时回落西班牙语
-- 图片只保存资源服务的 OSS 文件编号, 不保存访问地址
-- ----------------------------

-- ----------------------------
-- 1、商品分类表(最多两级)
-- ----------------------------
create table mall_category (
  category_id       bigint(20)      not null                   comment '分类ID',
  parent_id         bigint(20)      default 0                  comment '上级分类ID(0为一级分类,最多两级)',
  name_es           varchar(64)     default ''                 comment '西班牙语分类名(必填)',
  name_zh           varchar(64)     default ''                 comment '中文分类名',
  name_en           varchar(64)     default ''                 comment '英文分类名',
  icon_oss_id       bigint(20)                                 comment '分类图标OSS文件编号',
  sort_order        int(11)         default 0                  comment '显示顺序(越小越靠前)',
  status            varchar(16)     default 'ENABLE'           comment '状态(ENABLE启用 DISABLE停用)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                   comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                   comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (category_id),
  key idx_mall_category_parent (parent_id, status, sort_order)
) engine=innodb comment = '商品分类表';

-- ----------------------------
-- 2、商品表
-- ----------------------------
create table mall_goods (
  goods_id          bigint(20)      not null                   comment '商品ID',
  category_id       bigint(20)      not null                   comment '所属分类ID',
  goods_code        varchar(64)     default ''                 comment '商品编码(唯一)',
  brand             varchar(64)     default ''                 comment '品牌',
  model             varchar(128)    default ''                 comment '型号',
  name_es           varchar(128)    default ''                 comment '西班牙语商品名(必填)',
  name_zh           varchar(128)    default ''                 comment '中文商品名',
  name_en           varchar(128)    default ''                 comment '英文商品名',
  description_es    text                                       comment '西班牙语商品描述',
  description_zh    text                                       comment '中文商品描述',
  description_en    text                                       comment '英文商品描述',
  price             decimal(18,2)   default 0.00               comment '售价(含增值税)',
  original_price    decimal(18,2)                              comment '划线价(仅用于展示折扣,不低于售价)',
  currency          char(3)         default 'MXN'              comment '币种(默认MXN)',
  stock_quantity    int(11)         default 0                  comment '库存数量(商品总库存,不按门店区分)',
  warranty_months   int(11)         default 0                  comment '保修月数',
  cover_oss_id      bigint(20)      not null                   comment '封面图OSS文件编号',
  image_oss_ids     varchar(500)    default ''                 comment '详情图OSS文件编号(逗号分隔)',
  status            varchar(16)     default 'OFF_SHELF'        comment '上架状态(ON_SHELF上架 OFF_SHELF下架)',
  is_hot            char(1)         default '0'                comment '是否热门商品(0否 1是)',
  sort_order        int(11)         default 0                  comment '显示顺序(越小越靠前)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                   comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                   comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (goods_id),
  key idx_mall_goods_code (goods_code),
  key idx_mall_goods_category (category_id, status, sort_order),
  key idx_mall_goods_hot (is_hot, status, sort_order)
) engine=innodb comment = '商品表';

-- ----------------------------
-- 3、轮播图表
-- ----------------------------
create table mall_banner (
  banner_id         bigint(20)      not null                   comment '轮播图ID',
  title_es          varchar(128)    default ''                 comment '西班牙语标题',
  title_zh          varchar(128)    default ''                 comment '中文标题',
  title_en          varchar(128)    default ''                 comment '英文标题',
  image_oss_id      bigint(20)      not null                   comment '图片OSS文件编号',
  target_type       varchar(16)     default 'NONE'            comment '点击动作(NONE无 GOODS商品详情 PROMOTION促销活动 URL外部地址)',
  target_value      varchar(255)    default ''                 comment '点击目标值(商品ID/活动ID/地址)',
  sort_order        int(11)         default 0                  comment '显示顺序(越小越靠前)',
  status            varchar(16)     default 'ENABLE'           comment '状态(ENABLE启用 DISABLE停用)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                   comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                   comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (banner_id),
  key idx_mall_banner_status (status, sort_order)
) engine=innodb comment = '轮播图表';

-- ----------------------------
-- 4、促销活动表
-- ----------------------------
create table mall_promotion (
  promotion_id      bigint(20)      not null                   comment '促销活动ID',
  title_es          varchar(128)    default ''                 comment '西班牙语活动标题(必填)',
  title_zh          varchar(128)    default ''                 comment '中文活动标题',
  title_en          varchar(128)    default ''                 comment '英文活动标题',
  description_es    varchar(1000)   default ''                 comment '西班牙语活动描述',
  description_zh    varchar(1000)   default ''                 comment '中文活动描述',
  description_en    varchar(1000)   default ''                 comment '英文活动描述',
  cover_oss_id      bigint(20)      not null                   comment '封面图OSS文件编号',
  start_time        datetime        not null                   comment '活动开始时间(墨西哥城时间)',
  end_time          datetime        not null                   comment '活动结束时间(墨西哥城时间,须晚于开始时间)',
  sort_order        int(11)         default 0                  comment '显示顺序(越小越靠前)',
  status            varchar(16)     default 'ENABLE'           comment '状态(ENABLE启用 DISABLE停用)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                   comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                   comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (promotion_id),
  key idx_mall_promotion_time (status, start_time, end_time)
) engine=innodb comment = '促销活动表';

-- ----------------------------
-- 5、促销活动商品关联表(纯关系表,无删除标志,删除即物理删除)
-- ----------------------------
create table mall_promotion_goods (
  promotion_goods_id bigint(20)     not null                   comment '主键',
  promotion_id      bigint(20)      not null                   comment '促销活动ID',
  goods_id          bigint(20)      not null                   comment '商品ID',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                   comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                   comment '更新时间',
  primary key (promotion_goods_id),
  unique key uk_mall_promotion_goods (promotion_id, goods_id)
) engine=innodb comment = '促销活动商品关联表';

-- ----------------------------
-- 6、门店表
-- ----------------------------
create table mall_store (
  store_id          bigint(20)      not null                   comment '门店ID',
  name_es           varchar(128)    default ''                 comment '西班牙语门店名(必填)',
  name_zh           varchar(128)    default ''                 comment '中文门店名',
  name_en           varchar(128)    default ''                 comment '英文门店名',
  phone             varchar(20)     default ''                 comment '联系电话(含+52国家码)',
  whatsapp          varchar(20)     default ''                 comment '即时通讯号码(WhatsApp,含+52国家码)',
  business_hours    varchar(255)    default ''                 comment '营业时间',
  state             varchar(64)     default ''                 comment '州(必填)',
  municipality      varchar(64)     default ''                 comment '市/区(必填,城市筛选用)',
  colonia           varchar(64)     default ''                 comment '社区',
  street            varchar(128)    default ''                 comment '街道(必填)',
  num_exterior      varchar(16)     default ''                 comment '门牌号(外)',
  num_interior      varchar(16)     default ''                 comment '门牌号(内)',
  postal_code       varchar(10)     default ''                 comment '邮编CP',
  address_reference varchar(255)    default ''                 comment '参考地标',
  latitude          decimal(10,7)   not null                   comment '纬度(-90至90)',
  longitude         decimal(11,7)   not null                   comment '经度(-180至180)',
  iva_rate          decimal(5,2)    default 16.00              comment '适用增值税率IVA(百分比,默认16,边境优惠地区可为8)',
  support_pickup    char(1)         default '1'                comment '是否支持到店自提(0否 1是)',
  status            varchar(16)     default 'ENABLE'           comment '状态(ENABLE启用 DISABLE停用)',
  sort_order        int(11)         default 0                  comment '显示顺序(越小越靠前)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                   comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                   comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (store_id),
  key idx_mall_store_municipality (status, municipality),
  key idx_mall_store_postal_code (status, postal_code)
) engine=innodb comment = '门店表';

-- ----------------------------
-- 7、客户商城偏好表
-- ----------------------------
create table mall_member (
  member_id         bigint(20)      not null                   comment '主键',
  user_id           bigint(20)      not null                   comment '客户账号ID(关联sys_user.user_id)',
  lang              varchar(8)      default 'es'               comment '界面语言(es西班牙语 zh中文 en英文)',
  default_store_id  bigint(20)                                 comment '常用门店ID',
  last_latitude     decimal(10,7)                              comment '最近一次定位纬度',
  last_longitude    decimal(11,7)                              comment '最近一次定位经度',
  last_locate_time  datetime                                   comment '最近一次定位时间',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                   comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                   comment '更新时间',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (member_id),
  unique key uk_mall_member_user (user_id)
) engine=innodb comment = '客户商城偏好表';

-- ----------------------------
-- 8、订单表
-- ----------------------------
create table mall_order (
  order_id          bigint(20)      not null                   comment '订单ID',
  order_no          varchar(32)     default ''                 comment '订单编号(唯一)',
  pickup_code       varchar(16)     default ''                 comment '取货码(到店出示,唯一)',
  user_id           bigint(20)      not null                   comment '下单客户账号ID',
  store_id          bigint(20)      not null                   comment '自提门店ID',
  store_name_es     varchar(128)    default ''                 comment '下单时西班牙语门店名(冗余)',
  store_name_zh     varchar(128)    default ''                 comment '下单时中文门店名(冗余)',
  store_name_en     varchar(128)    default ''                 comment '下单时英文门店名(冗余)',
  contact_name      varchar(64)     default ''                 comment '联系人姓名',
  contact_phone     varchar(20)     default ''                 comment '联系电话(含+52国家码)',
  total_amount      decimal(18,2)   default 0.00               comment '应付总金额(含增值税)',
  iva_rate          decimal(5,2)    default 16.00              comment '增值税率IVA(百分比,取自自提门店)',
  iva_amount        decimal(18,2)   default 0.00               comment '增值税额IVA',
  subtotal_amount   decimal(18,2)   default 0.00               comment '税前金额',
  currency          char(3)         default 'MXN'              comment '币种(默认MXN)',
  invoice_required  char(1)         default '0'                comment '是否需要发票CFDI(0否 1是)',
  invoice_rfc       varchar(13)     default ''                 comment '发票购方税号RFC',
  invoice_name      varchar(255)    default ''                 comment '发票购方名称',
  invoice_tax_regime varchar(8)     default ''                 comment '发票购方税务身份(SAT税务身份代码)',
  invoice_postal_code varchar(10)   default ''                 comment '发票购方税务地址邮编',
  pay_type          varchar(32)     default 'CASH_ON_PICKUP'   comment '支付方式(CASH_ON_PICKUP到店付款,为分期预留)',
  status            varchar(16)     default 'UNPAID'           comment '订单状态(UNPAID待付款 COMPLETED已完成 CANCELLED已取消)',
  finish_time       datetime                                   comment '完成时间',
  cancel_time       datetime                                   comment '取消时间',
  cancel_by         varchar(16)     default ''                 comment '取消方(CUSTOMER客户 ADMIN后台)',
  cancel_reason     varchar(255)    default ''                 comment '取消原因',
  user_remark       varchar(500)    default ''                 comment '客户下单留言',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                   comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                   comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (order_id),
  unique key uk_mall_order_no (order_no),
  unique key uk_mall_order_pickup_code (pickup_code),
  key idx_mall_order_user (user_id, status),
  key idx_mall_order_store (store_id, status)
) engine=innodb comment = '订单表';

-- ----------------------------
-- 9、订单明细表
-- ----------------------------
create table mall_order_item (
  order_item_id     bigint(20)      not null                   comment '订单明细ID',
  order_id          bigint(20)      not null                   comment '订单ID',
  goods_id          bigint(20)      not null                   comment '商品ID',
  goods_name_es     varchar(128)    default ''                 comment '下单时西班牙语商品名(冗余)',
  goods_name_zh     varchar(128)    default ''                 comment '下单时中文商品名(冗余)',
  goods_name_en     varchar(128)    default ''                 comment '下单时英文商品名(冗余)',
  image_oss_id      bigint(20)                                 comment '下单时商品封面图OSS文件编号',
  price             decimal(18,2)   default 0.00               comment '下单时单价(含增值税)',
  quantity          int(11)         default 0                  comment '购买数量',
  subtotal_amount   decimal(18,2)   default 0.00               comment '小计金额(含增值税,等于单价乘以数量)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                   comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                   comment '更新时间',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (order_item_id),
  key idx_mall_order_item_order (order_id)
) engine=innodb comment = '订单明细表';
