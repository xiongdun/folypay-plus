-- 修复联系人角色 PERSONAL_REFERENCE(18字符) 超出 contact_role VARCHAR(16) 导致正式提交失败。
-- 适用于既有 MySQL 环境；全新初始化已并入三方言重建脚本。

ALTER TABLE credit_customer_contact
  MODIFY COLUMN contact_role VARCHAR(32) DEFAULT '' COMMENT '类别(PERSONAL_REFERENCE推荐人 SPOUSE配偶)';
