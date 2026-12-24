-- 身份验证Mock动态开关（MySQL增量，既有环境执行；默认关闭）。
-- 仅非生产环境加载Mock适配器；开启后OCR、活体、人证比对返回明确的MOCK成功结果。

INSERT INTO sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by,
                        create_time, update_by, update_time, remark)
SELECT 1761700000000000101, '信贷身份验证-Mock开关', 'credit.identity.mock.enabled', 'false', 'Y',
       1761000000000000103, 1761100000000000001, '2026-12-24 23:00:00', NULL, NULL,
       '仅非生产环境生效：true时OCR、活体、人证比对调用Mock供应商并返回成功结果；false使用真实供应商'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'credit.identity.mock.enabled');
