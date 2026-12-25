-- FolyPay-Plus credit installment product demo seed (MySQL 8.4)
-- Adds one ON_SHELF INSTALLMENT product so mall installment drafts can resolve a product from credit_product.
-- Uses a fixed example product ID; REPLACE updates only that ID. Do not run against production.
-- Run this file only against the intended credit database (polypay_plus_credit); take a backup first.

START TRANSACTION;
REPLACE INTO `credit_product` (
  `product_id`, `product_code`, `product_name`, `product_name_es`, `product_type`, `currency`,
  `credit_mode`, `min_amount`, `max_amount`, `min_term`, `max_term`, `term_unit`,
  `interest_rate`, `cat_rate`, `overdue_rate`, `late_fee`, `tax_rate`, `fee_rate`,
  `repay_method`, `support_channels`, `grace_days`, `effective_date`, `expire_date`,
  `biz_status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`,
  `remark`, `del_flag`, `risk_auto_grant`
) VALUES (
  910000000000004100, 'INSTALLMENT_MX_STD', '消费分期标准产品', 'Pago a plazos estándar',
  'INSTALLMENT', 'MXN', 'SINGLE', 1000.00, 100000.00, 1, 36, 'MONTH',
  0.120000, 0.180000, 0.050000, 0.00, 0.160000, 0.000000,
  'EQUAL_INSTALLMENT', 'SPEI,OXXO,CARD', 0,
  DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 1 YEAR),
  'ON_SHELF', NULL, NULL, NOW(), NULL, NOW(),
  'Development/demo installment product; do not run against production', '0', 'Y'
);
COMMIT;
