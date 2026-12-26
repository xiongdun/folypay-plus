package com.folypay.credit.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 信贷增强数据库脚本测试：MySQL/PostgreSQL 增量与回滚可在测试库执行、重复迁移成功，
 * 三种方言重建脚本包含全部新增表、字段与每表 10 条测试记录。
 */
class CreditEnhancementSchemaTest {

    private static final List<String> NEW_TABLES = List.of(
        "credit_product_risk_config", "credit_collection_case", "credit_collection_assignment",
        "credit_collection_promise", "credit_behavior_event", "credit_risk_step_up",
        "credit_collection_assign_strategy", "credit_collection_contact_task", "credit_collection_contact_consent");

    private static final List<String> STUB_TABLES = List.of(
        "credit_product", "collection_record", "credit_customer_device",
        "credit_identity_verification", "credit_risk_action", "credit_approved_offer", "loan_apply");

    private static final List<String> NEW_COLUMNS = List.of(
        "current_risk_config_id", "structured_result", "structured_payload", "promise_amount", "contact_channel",
        "receipt_no", "device_hash", "proxy_flag", "sensor_consistent", "capture_version", "missing_reason",
        "step_up_id", "attempt_limit", "attempt_no", "previous_amount", "adjusted_amount", "previous_term",
        "adjusted_term", "previous_rate", "adjusted_rate", "line_change_type", "collection_case_id", "promise_id",
        "risk_snapshot", "risk_snapshot_hash", "risk_decision_expire_time", "approved_amount", "approved_term", "approved_rate");

    @Test
    void mysqlIncrementalAndRollbackExecuteInH2AndAreRepeatable() throws Exception {
        verifyMigration("script/sql/legacy/ry-credit-enhancement.sql",
            "script/sql/legacy/ry-credit-enhancement-rollback.sql",
            "jdbc:h2:mem:credit_enhancement_mysql;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    }

    @Test
    void postgresIncrementalAndRollbackExecuteInH2AndAreRepeatable() throws Exception {
        verifyMigration("script/sql/legacy/postgres/postgres_ry_credit_enhancement.sql",
            "script/sql/legacy/postgres/postgres_ry_credit_enhancement_rollback.sql",
            "jdbc:h2:mem:credit_enhancement_pg;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    }

    @Test
    void fullRebuildScriptsContainNewSchemaAndTenTestRowsPerTable() throws Exception {
        List<String> rebuilds = List.of(
            "script/sql/mysql/8.4/02_polypay_plus_credit.sql",
            "script/sql/postgresql/13.6-14.2/02_polypay_plus_credit.sql",
            "script/sql/oracle/12c/02_polypay_plus_credit.sql");
        for (String rebuild : rebuilds) {
            String content = Files.readString(projectPath(rebuild));
            for (String table : NEW_TABLES) {
                assertTrue(Pattern.compile("(?i)create table\\s+(?:if not exists\\s+)?[`\"]?" + table + "[`\"]?\\s*\\(")
                    .matcher(content).find(), "重建脚本缺少新表 " + table + ": " + rebuild);
                long rows = Pattern.compile("(?im)^\\s*INSERT INTO\\s+[`\"]?" + table + "[`\"]?\\s*\\(")
                    .matcher(content).results().count();
                assertTrue(rows >= 10, "重建脚本测试记录不足 10 条 " + table + ": " + rebuild + "=" + rows);
            }
            for (String column : NEW_COLUMNS) {
                assertTrue(content.toLowerCase().contains(column), "重建脚本缺少字段 " + column + ": " + rebuild);
            }
        }
    }

    private void verifyMigration(String migrationPath, String rollbackPath, String url) throws Exception {
        String migration = Files.readString(projectPath(migrationPath));
        String rollback = Files.readString(projectPath(rollbackPath));
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            for (String table : STUB_TABLES) {
                statement.execute("create table " + table + " (id bigint primary key)");
            }
            execute(statement, migration);
            assertTrue(columnExists(connection, "credit_product", "current_risk_config_id"));
            assertTrue(columnExists(connection, "credit_customer_device", "device_hash"));
            assertTrue(columnExists(connection, "credit_risk_action", "collection_case_id"));
            assertTrue(columnExists(connection, "loan_apply", "risk_snapshot"));
            assertTrue(columnExists(connection, "loan_apply", "approved_amount"));
            for (String table : NEW_TABLES) {
                assertTrue(tableExists(connection, table), "迁移后缺少表:" + table);
            }
            execute(statement, rollback);
            assertFalse(columnExists(connection, "credit_product", "current_risk_config_id"));
            assertFalse(columnExists(connection, "credit_customer_device", "device_hash"));
            assertFalse(columnExists(connection, "credit_risk_action", "collection_case_id"));
            assertFalse(columnExists(connection, "loan_apply", "risk_snapshot"));
            assertFalse(columnExists(connection, "loan_apply", "approved_amount"));
            for (String table : NEW_TABLES) {
                assertFalse(tableExists(connection, table), "回滚后表仍存在:" + table);
            }
            execute(statement, migration);
            assertTrue(columnExists(connection, "credit_product", "current_risk_config_id"));
            for (String table : NEW_TABLES) {
                assertTrue(tableExists(connection, table), "重复迁移后缺少表:" + table);
            }
        }
    }

    private static boolean tableExists(Connection connection, String table) throws Exception {
        try (ResultSet result = connection.getMetaData().getTables(null, null, table, new String[]{"TABLE"})) {
            return result.next();
        }
    }

    private static boolean columnExists(Connection connection, String table, String column) throws Exception {
        try (ResultSet result = connection.getMetaData().getColumns(null, null, table, column)) {
            return result.next();
        }
    }

    private static void execute(Statement statement, String script) throws Exception {
        String withoutComments = Arrays.stream(script.split("\\R"))
            .filter(line -> !line.stripLeading().startsWith("--"))
            .collect(Collectors.joining("\n"));
        for (String sql : withoutComments.split(";")) {
            if (!sql.isBlank()) {
                statement.execute(sql.trim());
            }
        }
    }

    private static Path projectPath(String relative) {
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
