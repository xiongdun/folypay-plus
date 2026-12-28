package com.folypay.mall.store;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class StoreAssistedOrderMigrationH2Test {
    private static final String URL = "jdbc:h2:mem:store_assisted_migration;MODE=PostgreSQL;"
        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

    @Test
    void assistedOrderPostgresMigrationIsRepeatableAndRollbackRestoresPreChangeSchema() throws Exception {
        try (Connection connection = DriverManager.getConnection(URL, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("drop all objects");
            statement.execute("create table mall_order (order_id bigint primary key, user_id bigint not null,"
                + " source varchar(16), store_id bigint, status varchar(32))");
            statement.execute("create table store_evidence (evidence_id bigint primary key)");
            statement.execute("create table mall_goods (goods_id bigint primary key)");
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(
                script("postgres", "ry-mall-store-assisted-order.sql")));
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(
                script("postgres", "ry-mall-store-assisted-order.sql")));

            assertTrue(column(connection, "mall_order", "claim_status"));
            assertTrue(column(connection, "mall_order", "contact_phone_hash"));
            assertTrue(column(connection, "mall_order", "contact_phone_region"));
            assertTrue(column(connection, "mall_order", "collection_source"));
            assertTrue(column(connection, "mall_order", "user_id"));
            assertTrue(column(connection, "store_evidence", "emergency_contact_relationship"));
            assertTrue(column(connection, "mall_goods", "min_down_payment"));
            assertTrue(table(connection, "mall_order_claim"));
            assertTrue(index(connection, "mall_order", "idx_mall_order_claim_phone"));
            assertTrue(index(connection, "mall_order_claim", "uk_mall_order_claim_order"));

            statement.executeUpdate("insert into mall_order (order_id, source) values (1, 'STORE_ASSISTED')");
            statement.executeUpdate("delete from mall_order where order_id = 1");
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(
                script("postgres", "ry-mall-store-assisted-order-rollback.sql")));
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(
                script("postgres", "ry-mall-store-assisted-order-rollback.sql")));

            assertFalse(column(connection, "mall_order", "claim_status"));
            assertFalse(column(connection, "mall_order", "contact_phone_hash"));
            assertFalse(column(connection, "mall_order", "contact_phone_region"));
            assertFalse(column(connection, "mall_order", "collection_source"));
            assertFalse(column(connection, "store_evidence", "emergency_contact_relationship"));
            assertFalse(column(connection, "mall_goods", "min_down_payment"));
            assertFalse(table(connection, "mall_order_claim"));
            assertFalse(index(connection, "mall_order", "idx_mall_order_claim_phone"));
            assertTrue(notNull(connection, "mall_order", "user_id"));
        }
    }

    @Test
    void mysqlIncrementalScriptUsesGuardedDynamicStatementsAndBaselineContainsSchema() throws Exception {
        String mysql = Files.readString(script("", "ry-mall-store-assisted-order.sql"));
        String rollback = Files.readString(script("", "ry-mall-store-assisted-order-rollback.sql"));
        assertTrue(mysql.contains("information_schema.columns"));
        assertTrue(mysql.contains("information_schema.statistics"));
        assertTrue(mysql.contains("create table if not exists mall_order_claim"));
        assertTrue(rollback.contains("information_schema.columns"));
        assertTrue(rollback.contains("drop table if exists mall_order_claim"));
        for (String schema : new String[]{
            "script/sql/mysql/8.4/03_polypay_plus_mall.sql",
            "script/sql/postgresql/13.6-14.2/03_polypay_plus_mall.sql",
            "script/sql/oracle/12c/03_polypay_plus_mall.sql"}) {
            String content = Files.readString(projectPath(schema));
            for (String token : new String[]{"mall_order_claim", "claim_status", "contact_phone_hash",
                "contact_phone_region", "collection_source", "emergency_contact_relationship", "min_down_payment"}) {
                assertTrue(content.toLowerCase().contains(token), schema + " 缺少 " + token);
            }
        }
    }

    @Test
    void oracleIncrementalScriptsAreGuardedAndBaselineContainsSchema() throws Exception {
        String incremental = Files.readString(script("oracle", "ry-mall-store-assisted-order.sql"));
        String rollback = Files.readString(script("oracle", "ry-mall-store-assisted-order-rollback.sql"));
        for (String token : new String[]{"user_tab_columns", "user_indexes", "user_tables",
            "modify (user_id null)", "claim_status", "contact_phone_hash", "contact_phone_region",
            "collection_source", "mall_order_claim", "emergency_contact_relationship", "min_down_payment"}) {
            assertTrue(incremental.toLowerCase().contains(token.toLowerCase()), "Oracle 增量缺少 " + token);
        }
        for (String token : new String[]{"user_tab_columns", "user_indexes", "user_tables",
            "drop table mall_order_claim", "drop column claim_status", "modify (user_id not null)",
            "drop column min_down_payment", "drop column emergency_contact_relationship"}) {
            assertTrue(rollback.toLowerCase().contains(token.toLowerCase()), "Oracle 回滚缺少 " + token);
        }
        String baseline = Files.readString(projectPath("script/sql/oracle/12c/03_polypay_plus_mall.sql"));
        for (String token : new String[]{"MALL_ORDER_CLAIM", "CLAIM_STATUS", "CONTACT_PHONE_HASH",
            "CONTACT_PHONE_REGION", "COLLECTION_SOURCE", "EMERGENCY_CONTACT_RELATIONSHIP", "MIN_DOWN_PAYMENT"}) {
            assertTrue(baseline.contains(token), "Oracle 基线缺少 " + token);
        }
    }

    private boolean column(Connection connection, String table, String column) throws Exception {
        try (ResultSet result = connection.getMetaData().getColumns(null, null, table, column)) {
            return result.next();
        }
    }

    private boolean table(Connection connection, String table) throws Exception {
        try (ResultSet result = connection.getMetaData().getTables(null, null, table, new String[]{"TABLE"})) {
            return result.next();
        }
    }

    private boolean index(Connection connection, String table, String index) throws Exception {
        try (ResultSet result = connection.getMetaData().getIndexInfo(null, null, table, false, false)) {
            while (result.next()) {
                if (index.equalsIgnoreCase(result.getString("INDEX_NAME"))) return true;
            }
            return false;
        }
    }

    private boolean notNull(Connection connection, String table, String column) throws Exception {
        try (ResultSet result = connection.getMetaData().getColumns(null, null, table, column)) {
            return result.next() && result.getInt("NULLABLE") == java.sql.DatabaseMetaData.columnNoNulls;
        }
    }

    private Path script(String directory, String name) {
        Path current = Path.of("").toAbsolutePath();
        for (int i = 0; i < 6; i++) {
            Path candidate = current.resolve("script/sql/legacy").resolve(directory).resolve(name);
            if (Files.exists(candidate)) return candidate;
            current = current.getParent();
        }
        throw new IllegalStateException("找不到代客订单迁移脚本 " + name);
    }

    private Path projectPath(String relative) {
        Path current = Path.of("").toAbsolutePath();
        while (current != null) {
            Path candidate = current.resolve(relative);
            if (Files.exists(candidate)) return candidate;
            current = current.getParent();
        }
        throw new IllegalStateException("找不到项目文件 " + relative);
    }
}
