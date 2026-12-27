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
import java.util.Locale;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 风险异步决策增量索引与回滚脚本在 H2 的 MySQL/PostgreSQL 方言模式执行验证。
 */
class RiskAsyncDecisionStreamSchemaTest {

    private static final List<String> INDEXES = List.of(
        "idx_risk_decision_recovery", "idx_risk_outbox_claim");

    @Test
    void mysqlMigrationAndRollbackAreRepeatable() throws Exception {
        verify("script/sql/legacy/ry-risk-async-decision-stream.sql",
            "script/sql/legacy/ry-risk-async-decision-stream-rollback.sql",
            "jdbc:h2:mem:risk_async_stream_mysql;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    }

    @Test
    void postgresMigrationAndRollbackAreRepeatable() throws Exception {
        verify("script/sql/legacy/postgres/postgres_ry_risk_async_decision_stream.sql",
            "script/sql/legacy/postgres/postgres_ry_risk_async_decision_stream_rollback.sql",
            "jdbc:h2:mem:risk_async_stream_pg;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    }

    private void verify(String migrationPath, String rollbackPath, String url) throws Exception {
        String migration = Files.readString(projectPath(migrationPath));
        String rollback = Files.readString(projectPath(rollbackPath));
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("create table risk_decision (decision_id bigint primary key, "
                + "archive_status varchar(16), final_flag char(1), process_status varchar(32), "
                + "request_time timestamp, start_time timestamp)");
            statement.execute("create table risk_outbox_event (outbox_id bigint primary key, "
                + "publish_status varchar(16), available_time timestamp, next_retry_time timestamp)");
            execute(statement, migration);
            for (String index : INDEXES) {
                assertTrue(indexExists(connection, index), "迁移后缺少索引:" + index);
            }
            execute(statement, rollback);
            for (String index : INDEXES) {
                assertFalse(indexExists(connection, index), "回滚后索引仍存在:" + index);
            }
            execute(statement, migration);
            for (String index : INDEXES) {
                assertTrue(indexExists(connection, index), "重复迁移后缺少索引:" + index);
            }
        }
    }

    private static boolean indexExists(Connection connection, String index) throws Exception {
        try (ResultSet result = connection.getMetaData().getIndexInfo(null, null, "risk_decision", false, false)) {
            while (result.next()) {
                if (index.equalsIgnoreCase(result.getString("INDEX_NAME"))) {
                    return true;
                }
            }
        }
        try (ResultSet result = connection.getMetaData().getIndexInfo(null, null, "risk_outbox_event", false, false)) {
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
