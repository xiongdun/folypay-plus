-- FOAL 渠道结构回滚（PostgreSQL）。仅用于从未承载在途业务的环境。
-- 生产功能回滚不得删除表：关闭 new-orders-enabled，继续查单、Outbox 和对账恢复。
drop table if exists mall_foal_reconcile_difference;
drop table if exists mall_foal_outbox_event;
drop table if exists mall_foal_inbound_event;
drop table if exists mall_foal_channel_request;
drop table if exists mall_foal_sync_checkpoint;
drop table if exists mall_foal_external_mapping;
