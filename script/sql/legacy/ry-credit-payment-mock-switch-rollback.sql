-- 回滚支付Mock动态开关（MySQL）。删除前应先确认没有在途MOCK支付交易。

DELETE FROM sys_config WHERE config_key = 'credit.payment.mock.enabled';
