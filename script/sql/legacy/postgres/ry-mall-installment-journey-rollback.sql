-- ============================================================
-- 商城客户分期旅程回滚脚本(PostgreSQL)
-- 仅用于尚未承载在途申请的数据变更回滚;生产回滚不得删除在途证据
-- ============================================================

drop table if exists mall_installment_submission;
drop table if exists mall_installment_draft;
