-- mall-online-offline-purchase 商城回滚(MySQL)；仅在新表无需要保留的业务数据时执行
alter table mall_order drop index idx_mall_order_purchase_process;
alter table mall_order drop column purchase_process_id;
drop table mall_order_delivery;
drop table mall_fulfillment_profile;
drop table mall_purchase_outbox;
drop table mall_purchase_order_request;
drop table mall_collection_refund;
drop table mall_collection_order;
drop table mall_purchase_process_event;
drop table mall_store_visit;
drop table mall_visit_pass;
drop table mall_purchase_process;
