-- 回滚 mall-online-offline-purchase 信贷版本化增量；旧申请及原合同/额度事实不改写
DROP TABLE IF EXISTS credit_approved_offer;
DROP TABLE IF EXISTS credit_apply_version;
ALTER TABLE credit_apply
    DROP INDEX uk_credit_apply_version_key,
    DROP COLUMN versioned_business_key,
    DROP COLUMN mall_user_id;
