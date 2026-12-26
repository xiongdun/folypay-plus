package com.folypay.risk.config;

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
 * 风控增强数据库脚本测试：MySQL/PostgreSQL 增量与回滚可在测试库执行、重复迁移成功，
 * 三种方言重建脚本包含全部新增表、字段与每表 10 条测试记录。
 */
class RiskEnhancementSchemaTest {

    private static final List<String> NEW_TABLES = List.of(
        "risk_feature_fact", "risk_feature_value", "risk_relation_node", "risk_relation_edge",
        "risk_list_hit_fact", "risk_list_label_sample", "risk_list_feature_wide",
        "risk_list_institution_dim", "risk_list_product_dim", "risk_external_budget",
        "risk_external_cache", "risk_model_monitor_snapshot", "risk_strategy_shadow_diff",
        "risk_insider_fact", "risk_insider_alert", "risk_postloan_strategy", "risk_postloan_strategy_version",
        "risk_postloan_strategy_diff", "risk_metric_definition", "risk_external_cost_record");

    private static final List<String> STUB_TABLES = List.of(
        "risk_decision", "risk_decision_rule_hit", "risk_decision_model", "risk_strategy_version",
        "risk_strategy_node", "risk_strategy_release", "risk_sample", "risk_sample_label", "risk_list_entry",
        "risk_action", "risk_alert", "risk_behavior_view", "risk_collection_outcome");

    private static final List<String> NEW_COLUMNS = List.of(
        "decision_domain", "disposition_json", "suggest_down_payment_rate", "suggest_down_payment_amount",
        "earliest_disburse_time", "latency_budget_ms", "wait_reason", "contribution_json", "degrade_code",
        "degrade_policy_json", "node_semantics_json", "degrade_path", "timeout_ms", "auto_generated_flag",
        "auto_matured_flag", "list_category", "dispatch_mode", "approval_history_json", "required_approvals",
        "second_approver", "alert_category", "closure_history", "confirmed_by", "handled_action",
        "maturity_status", "observation_end_time", "store_code", "off_hours_count_7d");

    @Test
    void mysqlIncrementalAndRollbackExecuteInH2AndAreRepeatable() throws Exception {
        verifyMigration("script/sql/legacy/ry-risk-enhancement.sql",
            "script/sql/legacy/ry-risk-enhancement-rollback.sql",
            "jdbc:h2:mem:risk_enhancement_mysql;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    }

    @Test
    void postgresIncrementalAndRollbackExecuteInH2AndAreRepeatable() throws Exception {
        verifyMigration("script/sql/legacy/postgres/postgres_ry_risk_enhancement.sql",
            "script/sql/legacy/postgres/postgres_ry_risk_enhancement_rollback.sql",
            "jdbc:h2:mem:risk_enhancement_pg;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    }

    @Test
    void fullRebuildScriptsContainNewSchemaAndTenTestRowsPerTable() throws Exception {
        List<String> rebuilds = List.of(
            "script/sql/mysql/8.4/04_polypay_plus_risk.sql",
            "script/sql/postgresql/13.6-14.2/04_polypay_plus_risk.sql",
            "script/sql/oracle/12c/04_polypay_plus_risk.sql");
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
            statement.execute("create table risk_decision (decision_id bigint primary key, decision_time timestamp(3))");
            statement.execute("create table risk_sample (sample_id bigint primary key, decision_id bigint, sample_type varchar(32))");
            statement.execute("create table risk_list_entry (entry_id bigint primary key, entry_status varchar(16), expire_time timestamp(3))");
            for (String table : STUB_TABLES) {
                if (!List.of("risk_decision", "risk_sample", "risk_list_entry").contains(table)) {
                    statement.execute("create table " + table + " (id bigint primary key)");
                }
            }
            execute(statement, migration);
            assertTrue(columnExists(connection, "risk_decision", "decision_domain"));
            assertTrue(columnExists(connection, "risk_strategy_node", "node_semantics_json"));
            for (String table : NEW_TABLES) {
                assertTrue(tableExists(connection, table), "迁移后缺少表:" + table);
            }
            execute(statement, rollback);
            assertFalse(columnExists(connection, "risk_decision", "decision_domain"));
            assertFalse(columnExists(connection, "risk_strategy_node", "node_semantics_json"));
            for (String table : NEW_TABLES) {
                assertFalse(tableExists(connection, table), "回滚后表仍存在:" + table);
            }
            execute(statement, migration);
            assertTrue(columnExists(connection, "risk_decision", "decision_domain"));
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
