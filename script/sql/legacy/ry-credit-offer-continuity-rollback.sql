-- 回滚版本化授信方案绝对时效扩展（MySQL）；不改写旧方案事实。

ALTER TABLE credit_approved_offer
  DROP COLUMN sign_valid_until,
  DROP COLUMN valid_until_zone;
