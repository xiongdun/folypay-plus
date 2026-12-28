-- 版本化授信方案绝对时效与独立签署期限（MySQL）
-- 仅增加可空列，历史方案保持 NULL 并按原部署系统时区解释，不改写任何既有截止时间。

ALTER TABLE credit_approved_offer
  ADD COLUMN valid_until_zone VARCHAR(64) DEFAULT NULL COMMENT '新方案有效期业务时区；历史空值按部署系统时区解释',
  ADD COLUMN sign_valid_until DATETIME(6) DEFAULT NULL COMMENT '客户确认后的独立签署截止时间';
