-- 回滚身份验证Mock动态开关（MySQL）。删除前应先确认没有在途MOCK身份验证。

DELETE FROM sys_config WHERE config_key = 'credit.identity.mock.enabled';
