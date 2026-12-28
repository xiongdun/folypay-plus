-- 版本化授信方案绝对时效与独立签署期限（PostgreSQL）
-- 仅增加可空列，历史方案保持 NULL 并按原部署系统时区解释。

ALTER TABLE credit_approved_offer
  ADD COLUMN IF NOT EXISTS valid_until_zone varchar(64) DEFAULT NULL,
  ADD COLUMN IF NOT EXISTS sign_valid_until timestamp(3) DEFAULT NULL;

COMMENT ON COLUMN credit_approved_offer.valid_until_zone IS '新方案有效期业务时区；历史空值按部署系统时区解释';
COMMENT ON COLUMN credit_approved_offer.sign_valid_until IS '客户确认后的独立签署截止时间';
