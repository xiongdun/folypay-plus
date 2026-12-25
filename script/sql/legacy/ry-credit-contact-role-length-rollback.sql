-- 回滚联系人角色列长度（MySQL）。执行前须确认不存在超过16字符的 contact_role 数据。

ALTER TABLE credit_customer_contact
  MODIFY COLUMN contact_role VARCHAR(16) DEFAULT '' COMMENT '类别(PERSONAL_REFERENCE推荐人 SPOUSE配偶)';
