-- FOAL 渠道结构回滚（MySQL）。仅用于从未承载在途业务的环境。
-- 生产功能回滚不得执行本脚本：关闭 new-orders-enabled 并恢复上一配置组，保留在途恢复证据。
drop table if exists mall_foal_reconcile_difference;
drop table if exists mall_foal_outbox_event;
drop table if exists mall_foal_inbound_event;
drop table if exists mall_foal_channel_request;
drop table if exists mall_foal_sync_checkpoint;
drop table if exists mall_foal_external_mapping;
