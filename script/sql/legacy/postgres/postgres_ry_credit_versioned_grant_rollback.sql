-- 回滚 mall-online-offline-purchase 信贷版本化增量；旧申请及原合同/额度事实不改写
DROP TABLE IF EXISTS credit_approved_offer;
DROP TABLE IF EXISTS credit_apply_version;
DROP INDEX IF EXISTS uk_credit_apply_version_key;
ALTER TABLE credit_apply DROP COLUMN IF EXISTS versioned_business_key;
ALTER TABLE credit_apply DROP COLUMN IF EXISTS mall_user_id;
