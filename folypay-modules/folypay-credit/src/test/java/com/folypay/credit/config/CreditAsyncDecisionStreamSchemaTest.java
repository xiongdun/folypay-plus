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
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * credit 异步决策增量索引与回滚脚本在 H2 的 MySQL/PostgreSQL 方言模式执行验证。
 */
class CreditAsyncDecisionStreamSchemaTest {

    private static final Map<String, List<String>> TABLE_INDEXES = Map.of(
        "credit_outbox_event", List.of("idx_credit_outbox_pending"),
        "credit_apply", List.of("idx_credit_apply_reconcile"),
        "credit_apply_version", List.of("idx_credit_apply_version_apply_status"),
        "loan_apply", List.of("idx_loan_apply_reconcile"),
        "credit_risk_action", List.of("idx_credit_risk_action_reconcile"),
        "credit_installment_supplement", List.of("idx_credit_supplement_reassess_request",
            "idx_credit_supplement_reconcile"));

    @Test
    void mysqlMigrationAndRollbackAreRepeatable() throws Exception {
        verify("script/sql/legacy/ry-credit-async-decision-stream.sql",
            "script/sql/legacy/ry-credit-async-decision-stream-rollback.sql",
            "jdbc:h2:mem:credit_async_stream_mysql;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    }

    @Test
    void postgresMigrationAndRollbackAreRepeatable() throws Exception {
        verify("script/sql/legacy/postgres/postgres_ry_credit_async_decision_stream.sql",
            "script/sql/legacy/postgres/postgres_ry_credit_async_decision_stream_rollback.sql",
            "jdbc:h2:mem:credit_async_stream_pg;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    }

    private void verify(String migrationPath, String rollbackPath, String url) throws Exception {
        String migration = Files.readString(projectPath(migrationPath));
        String rollback = Files.readString(projectPath(rollbackPath));
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("create table credit_outbox_event (outbox_id bigint primary key, "
                + "event_type varchar(64), publish_status varchar(32), next_retry_time timestamp)");
            statement.execute("create table credit_apply (apply_id bigint primary key, "
                + "biz_status varchar(32), process_status varchar(32), create_time timestamp)");
            statement.execute("create table credit_apply_version (version_id bigint primary key, "
                + "apply_id bigint, status varchar(32), risk_request_id varchar(128))");
            statement.execute("create table loan_apply (loan_apply_id bigint primary key, "
                + "biz_status varchar(32), process_status varchar(32), create_time timestamp)");
            statement.execute("create table credit_risk_action (credit_action_id bigint primary key, "
                + "action_type varchar(32), action_status varchar(32), create_time timestamp)");
            statement.execute("create table credit_installment_supplement (supplement_id bigint primary key, "
                + "reassessment_request_id varchar(128), status varchar(32), create_time timestamp)");
            execute(statement, migration);
            assertIndexes(connection, true);
            execute(statement, rollback);
            assertIndexes(connection, false);
            execute(statement, migration);
            assertIndexes(connection, true);
        }
    }

    private static void assertIndexes(Connection connection, boolean expected) throws Exception {
        for (Map.Entry<String, List<String>> entry : TABLE_INDEXES.entrySet()) {
            for (String index : entry.getValue()) {
                boolean exists = indexExists(connection, entry.getKey(), index);
                assertTrue(exists == expected,
                    (expected ? "迁移后缺少索引:" : "回滚后索引仍存在:") + entry.getKey() + "." + index);
            }
        }
    }

    private static boolean indexExists(Connection connection, String table, String index) throws Exception {
        try (ResultSet result = connection.getMetaData().getIndexInfo(null, null, table, false, false)) {
            while (result.next()) {
                if (index.equalsIgnoreCase(result.getString("INDEX_NAME"))) {
                    return true;
                }
            }
        }
        return false;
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
