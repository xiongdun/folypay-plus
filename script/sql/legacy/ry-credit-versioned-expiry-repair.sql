-- ============================================================
-- 修复版本化授信合同/额度到期日误用方案有效期(30分钟)的历史数据(MySQL)
-- 范围: credit_contract / credit_line
-- 目标库: ry-credit (业务表)
-- 说明: 仅修复到期日与关联核准方案 valid_until 相同的记录，改为产品到期日；
--       执行后在客户端点击“重新发起放款”即可继续放款。
-- ============================================================

UPDATE credit_contract cc
JOIN credit_approved_offer o ON o.contract_id = cc.contract_id
JOIN credit_product p ON p.product_id = cc.product_id
SET cc.expire_date = p.expire_date
WHERE cc.expire_date IS NOT NULL
  AND o.valid_until IS NOT NULL
  AND ABS(TIMESTAMPDIFF(SECOND, o.valid_until, cc.expire_date)) <= 1;

UPDATE credit_line cl
JOIN credit_contract cc ON cc.contract_id = cl.credit_contract_id
JOIN credit_approved_offer o ON o.contract_id = cc.contract_id
JOIN credit_product p ON p.product_id = cl.product_id
SET cl.expire_date = p.expire_date
WHERE cl.expire_date IS NOT NULL
  AND o.valid_until IS NOT NULL
  AND ABS(TIMESTAMPDIFF(SECOND, o.valid_until, cl.expire_date)) <= 1;
