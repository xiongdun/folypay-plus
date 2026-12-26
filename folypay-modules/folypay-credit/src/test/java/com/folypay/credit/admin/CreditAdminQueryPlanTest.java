package com.folypay.credit.admin;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 管理端列表查询计划/索引与无逐条 Dubbo 的静态回归；真实可分页聚合由 H2 队列测试执行。
 */
class CreditAdminQueryPlanTest {

    @Test
    void creditAdminIndexesCoverBusinessNumberStatusAndTimelineQueries() throws Exception {
        String mysql = Files.readString(root("script/sql/legacy/ry-credit.sql"))
            + Files.readString(root("script/sql/legacy/ry-credit-risk-integration.sql"))
            + Files.readString(root("script/sql/legacy/ry-credit-installment.sql"))
            + Files.readString(root("script/sql/legacy/ry-credit-admin.sql"));
        StringBuilder postgresBuilder = new StringBuilder();
        try (var files = Files.list(root("script/sql/legacy/postgres"))) {
            for (Path file : files.filter(path -> path.getFileName().toString().matches("postgres_ry_credit.*\\.sql")
                && !path.getFileName().toString().contains("rollback")).toList()) {
                postgresBuilder.append(Files.readString(file));
            }
        }
        String postgres = postgresBuilder.toString();
        List<String> indexes = List.of(
            "idx_credit_apply_no", "idx_credit_apply_customer_time", "idx_credit_apply_risk_decision",
            "idx_credit_customer_no", "idx_loan_apply_no", "idx_loan_contract_bill_no",
            "idx_loan_contract_credit_contract", "idx_repay_apply_loan_contract",
            "idx_repay_schedule_loan_period", "idx_repay_schedule_due_status",
            "idx_collection_record_loan_time", "idx_biz_status_log_biz_time", "idx_flow_node_log_biz_time");
        for (String index : indexes) {
            assertTrue(mysql.contains(index), "MySQL 缺少查询索引:" + index);
            assertTrue(postgres.contains(index), "PostgreSQL 缺少查询索引:" + index);
        }
    }

    @Test
    void queueAggregatesInDatabaseWithBoundedPageAndNoPerRecordDubbo() throws Exception {
        String mapper = Files.readString(root(
            "folypay-modules/folypay-credit/src/main/java/com/folypay/credit/admin/mapper/CreditCollectionAdminMapper.java"));
        String service = Files.readString(root(
            "folypay-modules/folypay-credit/src/main/java/com/folypay/credit/admin/service/CreditCollectionAdminService.java"));
        String audit = Files.readString(root(
            "folypay-modules/folypay-credit/src/main/java/com/folypay/credit/admin/service/CreditAuditAdminService.java"));
        assertTrue(mapper.contains("group by loan_contract_id"));
        assertTrue(mapper.contains("limit #{limit} offset #{offset}"));
        assertTrue(service.contains("properties.getMaxPageSize()"));
        assertTrue(service.contains("Math.min(Math.max(1, requestedSize), properties.getMaxPageSize())"));
        int queueStart = service.indexOf("public PageResult<CreditCollectionQueueItemVo> queue(");
        int queueEnd = service.indexOf("public CreditCollectionAdminDetailVo detail(", queueStart);
        assertFalse(service.substring(queueStart, queueEnd).contains("remote"), "队列分页不应逐条调用远程服务");
        assertFalse(audit.contains("@DubboReference"));
        assertFalse(audit.contains("RemoteRiskService"));
        assertFalse(audit.contains("RemoteMallService"));
    }

    private static Path root(String relative) {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (current != null) {
            Path candidate = current.resolve(relative);
            if (Files.exists(candidate)) {
                return candidate;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("未找到项目路径:" + relative);
    }
}
