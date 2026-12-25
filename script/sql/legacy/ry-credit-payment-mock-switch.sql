-- 支付Mock动态开关（MySQL增量，既有环境执行；默认关闭）。
-- 仅非生产环境加载Mock适配器；开启后首付、放款、还款通过Mock适配器模拟渠道，不依赖真实渠道配置。

INSERT INTO sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by,
                        create_time, update_by, update_time, remark)
SELECT 1761700000000000102, '信贷支付-Mock开关', 'credit.payment.mock.enabled', 'false', 'Y',
       1761000000000000103, 1761100000000000001, '2026-12-25 09:30:00', NULL, NULL,
       '仅非生产环境生效：true时首付、放款、还款通过Mock适配器模拟渠道，不依赖真实渠道配置；false使用真实渠道'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'credit.payment.mock.enabled');
