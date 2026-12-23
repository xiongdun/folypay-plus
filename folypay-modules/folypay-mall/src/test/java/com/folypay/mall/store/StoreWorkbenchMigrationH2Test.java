package com.folypay.mall.store;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

/** PostgreSQL 增量在 H2 兼容模式下真实执行，并验证原子兑换与唯一约束。 */
class StoreWorkbenchMigrationH2Test {
    private static final String URL = "jdbc:h2:mem:store_workbench;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

    @Test
    void migrationSupportsConcurrentSingleExchangeConstraintsAndRollback() throws Exception {
        Class.forName("org.h2.Driver");
        try (Connection connection = DriverManager.getConnection(URL, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("drop all objects");
            statement.execute("create table mall_order (order_id bigint primary key, store_id bigint, status varchar(32))");
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script("ry-mall-store-workbench.sql")));
        }
        try (Connection connection = DriverManager.getConnection(URL, "sa", "")) {
            try (PreparedStatement insert = connection.prepareStatement("insert into store_upload_ticket"
                + "(ticket_id,order_id,store_id,ticket_hash,generation,status,expire_at) values(1,100,20,?,1,'NEW',?)")) {
                insert.setString(1, "a".repeat(64));
                insert.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now().plusHours(1)));
                insert.executeUpdate();
            }
            int winners = concurrentConsume("a".repeat(64));
            assertEquals(1, winners, "同一 ticket 只能有一个原子兑换成功者");
            assertEquals(0, consume(connection, "a".repeat(64)), "重复兑换必须失败");
            connection.createStatement().executeUpdate("update store_upload_ticket set status='SUPERSEDED' where ticket_id=1");
            assertEquals(0, consume(connection, "a".repeat(64)), "撤销或重新出码后的旧 ticket 必须失效");
            connection.createStatement().executeUpdate("insert into store_evidence"
                + "(evidence_id,order_id,version,status,authorization_confirmed) values(1,100,1,'DRAFT',false)");
            assertThrows(Exception.class, () -> connection.createStatement().executeUpdate("insert into store_evidence"
                + "(evidence_id,order_id,version,status,authorization_confirmed) values(2,100,1,'DRAFT',false)"));
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script("ry-mall-store-workbench-rollback.sql")));
            try (ResultSet tables = connection.getMetaData().getTables(null, null, "store_%", null)) {
                assertFalse(tables.next(), "回滚后不应保留门店新表");
            }
        }
    }

    @Test
    void mysqlIncrementAndRollbackAlsoExecuteInH2MysqlMode() throws Exception {
        String mysqlUrl = "jdbc:h2:mem:store_workbench_mysql;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        try (Connection connection = DriverManager.getConnection(mysqlUrl, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("drop all objects");
            statement.execute("create table mall_order (order_id bigint primary key, store_id bigint, status varchar(32))");
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script("", "ry-mall-store-workbench.sql")));
            try (ResultSet tables = connection.getMetaData().getTables(null, null, "store_upload_ticket", null)) {
                assertTrue(tables.next());
            }
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script("", "ry-mall-store-workbench-rollback.sql")));
            try (ResultSet tables = connection.getMetaData().getTables(null, null, "store_upload_ticket", null)) {
                assertFalse(tables.next());
            }
        }
    }

    private int concurrentConsume(String hash) throws Exception {
        int workers = 12;
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < workers; i++) {
            results.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                try (Connection connection = DriverManager.getConnection(URL, "sa", "")) {
                    return consume(connection, hash);
                }
            }));
        }
        ready.await();
        start.countDown();
        int updated = 0;
        for (Future<Integer> result : results) updated += result.get();
        pool.shutdown();
        return updated;
    }

    private int consume(Connection connection, String hash) throws Exception {
        try (PreparedStatement update = connection.prepareStatement("update store_upload_ticket set status='REDEEMED',"
            + "redeemed_at=?,update_time=? where ticket_hash=? and status='NEW' and expire_at>?")) {
            Timestamp now = Timestamp.valueOf(LocalDateTime.now());
            update.setTimestamp(1, now);
            update.setTimestamp(2, now);
            update.setString(3, hash);
            update.setTimestamp(4, now);
            return update.executeUpdate();
        }
    }

    private Path script(String name) {
        return script("postgres", name);
    }

    private Path script(String directory, String name) {
        Path current = Path.of("").toAbsolutePath();
        for (int i = 0; i < 6; i++) {
            Path candidate = current.resolve("script/sql").resolve(directory).resolve(name);
            if (Files.exists(candidate)) return candidate;
            candidate = current.resolve("script/sql/legacy").resolve(directory).resolve(name);
            if (Files.exists(candidate)) return candidate;
            current = current.getParent();
        }
        throw new IllegalStateException("找不到门店迁移脚本 " + name);
    }
}
