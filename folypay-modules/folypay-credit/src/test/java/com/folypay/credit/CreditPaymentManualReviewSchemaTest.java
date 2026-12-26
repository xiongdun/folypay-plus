package com.folypay.credit;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 人工核对字段在完整 schema、增量脚本与回滚脚本中的结构契约。 */
class CreditPaymentManualReviewSchemaTest {

    private static final Pattern MYSQL_TABLE = Pattern.compile(
        "CREATE TABLE `credit_payment_order` \\((.*?)\\) ENGINE=", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern POSTGRES_TABLE = Pattern.compile(
        "CREATE TABLE \"credit_payment_order\" \\((.*?)\\);", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern ORACLE_TABLE = Pattern.compile(
        "CREATE TABLE \"CREDIT_PAYMENT_ORDER\" \\((.*?)\\);", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern COLUMN = Pattern.compile(
        "\\bmanual_review_status\\b[^\\n]*(?:\\bNOT NULL\\b[^\\n]*\\bDEFAULT 'NONE'"
            + "|\\bDEFAULT 'NONE'[^\\n]*\\bNOT NULL\\b)", Pattern.CASE_INSENSITIVE);

    @Test
    void mysqlIncrementalScriptAddsDefaultNoneAndRollbackRemovesColumns() throws Exception {
        String migration = Files.readString(projectPath("script/sql/legacy/ry-credit-payment-manual-review.sql"));
        String rollback = Files.readString(
            projectPath("script/sql/legacy/ry-credit-payment-manual-review-rollback.sql"));
        try (Connection connection = DriverManager.getConnection(
            "jdbc:h2:mem:credit_payment_manual_review_schema;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
            "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE credit_payment_order ("
                + "payment_order_id BIGINT PRIMARY KEY, "
                + "posting_error VARCHAR(500) DEFAULT NULL, "
                + "status VARCHAR(24) NOT NULL, "
                + "local_posting_status VARCHAR(24) NOT NULL DEFAULT 'NONE')");
            statement.execute("INSERT INTO credit_payment_order (payment_order_id, status) VALUES (1, 'SUCCESS')");
            execute(statement, migration);

            assertTrue(columnExists(connection, "manual_review_status"));
            assertTrue(columnExists(connection, "manual_reviewed_by"));
            assertTrue(columnExists(connection, "manual_reviewed_time"));
            assertTrue(columnExists(connection, "manual_review_reason"));
            try (ResultSet result = statement.executeQuery(
                "SELECT manual_review_status FROM credit_payment_order WHERE payment_order_id = 1")) {
                assertTrue(result.next());
                assertEquals("NONE", result.getString(1));
            }
            assertEquals("'NONE'", columnDefault(connection, "manual_review_status"));
            assertEquals("NO", columnNullable(connection, "manual_review_status"));

            statement.execute("INSERT INTO credit_payment_order (payment_order_id, status) VALUES (2, 'SUCCESS')");
            try (ResultSet result = statement.executeQuery(
                "SELECT manual_review_status FROM credit_payment_order WHERE payment_order_id = 2")) {
                assertTrue(result.next());
                assertEquals("NONE", result.getString(1));
            }

            execute(statement, rollback);
            assertFalse(columnExists(connection, "manual_review_status"));
            assertFalse(columnExists(connection, "manual_reviewed_by"));
            assertFalse(columnExists(connection, "manual_reviewed_time"));
            assertFalse(columnExists(connection, "manual_review_reason"));

            execute(statement, migration);
            assertTrue(columnExists(connection, "manual_review_status"));
        }
    }

    @Test
    void fullSchemasDefineManualReviewColumns() throws Exception {
        assertManualReviewColumns("script/sql/mysql/8.4/02_polypay_plus_credit.sql", MYSQL_TABLE);
        assertManualReviewColumns("script/sql/postgresql/13.6-14.2/02_polypay_plus_credit.sql", POSTGRES_TABLE);
        assertManualReviewColumns("script/sql/oracle/12c/02_polypay_plus_credit.sql", ORACLE_TABLE);
    }

    private void assertManualReviewColumns(String path, Pattern tablePattern) throws Exception {
        String content = Files.readString(projectPath(path));
        Matcher matcher = tablePattern.matcher(content);
        assertTrue(matcher.find(), "未找到 credit_payment_order 表定义: " + path);
        String tableBody = matcher.group(1).toLowerCase(Locale.ROOT);
        assertTrue(COLUMN.matcher(tableBody).find(), "manual_review_status 定义不完整: " + path);
        for (String column : new String[] {
            "manual_reviewed_by", "manual_reviewed_time", "manual_review_reason"
        }) {
            assertTrue(tableBody.contains(column), "缺少列 " + column + ": " + path);
        }
    }

    private static void execute(Statement statement, String script) throws Exception {
        StringBuilder cleaned = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.stripLeading().startsWith("--")) {
                cleaned.append(line).append('\n');
            }
        }
        for (String sql : cleaned.toString().split(";")) {
            if (!sql.isBlank()) {
                statement.execute(sql);
            }
        }
    }

    private static boolean columnExists(Connection connection, String column) throws Exception {
        try (ResultSet result = connection.getMetaData().getColumns(
            null, null, "credit_payment_order", column)) {
            return result.next();
        }
    }

    private static String columnDefault(Connection connection, String column) throws Exception {
        try (ResultSet result = connection.getMetaData().getColumns(
            null, null, "credit_payment_order", column)) {
            assertTrue(result.next());
            return result.getString("COLUMN_DEF");
        }
    }

    private static String columnNullable(Connection connection, String column) throws Exception {
        try (ResultSet result = connection.getMetaData().getColumns(
            null, null, "credit_payment_order", column)) {
            assertTrue(result.next());
            return result.getString("IS_NULLABLE");
        }
    }

    private static Path projectPath(String relative) {
        Path direct = Path.of(relative);
        if (Files.exists(direct)) {
            return direct;
        }
        return Path.of("..", "..").resolve(relative);
    }
}
