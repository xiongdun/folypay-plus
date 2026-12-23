-- 回滚信贷管理运营支撑表（仅在确认没有再运行的管理端实例后执行）
drop table if exists credit_admin_access_log;
drop table if exists credit_admin_collection_case;
drop table if exists credit_admin_review;
drop table if exists credit_admin_command;
