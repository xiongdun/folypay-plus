-- fix-credit-customer-kyc-snapshot: 按有效身份核验结果回刷客户快照 KYC 状态(PostgreSQL)
-- 执行前请备份 credit_customer。脚本幂等，可重复执行；不覆盖 FROZEN/BLACKLIST/CANCELED 等客户业务状态。

UPDATE credit_customer c
SET process_status = 'PASS',
    biz_status = CASE
        WHEN c.biz_status IS NULL OR c.biz_status = '' OR c.biz_status = 'POTENTIAL' THEN 'NORMAL'
        ELSE c.biz_status
    END
WHERE (c.process_status IS NULL OR c.process_status <> 'PASS')
  AND EXISTS (
      SELECT 1
      FROM credit_identity_verification v
      WHERE v.apply_id = c.apply_id
        AND v.valid_flag = 'Y'
        AND v.required_flag = true
  )
  AND NOT EXISTS (
      SELECT 1
      FROM credit_identity_verification v
      WHERE v.apply_id = c.apply_id
        AND v.valid_flag = 'Y'
        AND v.required_flag = true
        AND v.status <> 'PASS'
  );
