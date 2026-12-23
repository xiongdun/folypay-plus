package com.folypay.mall.integration.foal;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** PostgreSQL 增量在 H2 兼容模式执行，验证六类表的唯一约束和独立回滚。 */
class FoalChannelMigrationH2Test {

    private static final String URL = "jdbc:h2:mem:foal_channel;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
    private static final String MYSQL_URL = "jdbc:h2:mem:foal_channel_mysql;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

    @Test
    void migrationEnforcesMappingRequestEventOutboxAndReconcileUniqueness() throws Exception {
        Class.forName("org.h2.Driver");
        try (Connection connection = DriverManager.getConnection(URL, "sa", ""); Statement sql = connection.createStatement()) {
            sql.execute("drop all objects");
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script("ry-mall-foal-channel.sql")));
            sql.executeUpdate("insert into mall_foal_external_mapping(mapping_id,mapping_type,external_id,owner_system)"
                + " values(1,'ORDER','FOAL-1','NEW')");
            assertThatThrownBy(() -> sql.executeUpdate("insert into mall_foal_external_mapping(mapping_id,mapping_type,external_id,owner_system)"
                + " values(2,'ORDER','FOAL-1','NEW')")).hasMessageContaining("uk_mall_foal_mapping_external");

            sql.executeUpdate("insert into mall_foal_channel_request(request_pk,request_id,operation,internal_order_no,"
                + "external_order_no,payload_hash,status) values(1,'REQ-1','CREATE_ORDER','MALL-1','FOAL-1',"
                + "'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa','PENDING')");
            assertThatThrownBy(() -> sql.executeUpdate("insert into mall_foal_channel_request(request_pk,request_id,operation,"
                + "internal_order_no,payload_hash,status) values(2,'REQ-1','CREATE_ORDER','MALL-1',"
                + "'bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb','PENDING')"))
                .hasMessageContaining("uk_mall_foal_request_biz");

            String eventColumns = "mall_foal_inbound_event(event_pk,event_id,nonce,channel_code,event_type,event_timestamp,"
                + "received_time,order_no,owner_system,status,payload_hash)";
            sql.executeUpdate("insert into " + eventColumns + " values(1,'EVT-1','NONCE-1','FOAL','car.delivered',1,"
                + "current_timestamp,'FOAL-1','NEW','RECEIVED','cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc')");
            assertThatThrownBy(() -> sql.executeUpdate("insert into " + eventColumns + " values(2,'EVT-2','NONCE-1','FOAL',"
                + "'car.delivered',1,current_timestamp,'FOAL-1','NEW','RECEIVED',"
                + "'dddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddd')"))
                .hasMessageContaining("uk_mall_foal_event_nonce");

            sql.executeUpdate("insert into mall_foal_outbox_event(outbox_id,event_id,event_type,order_no,request_id,payload_hash,status)"
                + " values(1,'FOAL:EVENT:1','VEHICLE_DELIVERED','MALL-1','DELIVERY-1',"
                + "'eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee','PENDING')");
            assertThatThrownBy(() -> sql.executeUpdate("insert into mall_foal_outbox_event(outbox_id,event_id,event_type,order_no,"
                + "request_id,payload_hash,status) values(2,'FOAL:EVENT:1','VEHICLE_DELIVERED','MALL-1','DELIVERY-1',"
                + "'eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee','PENDING')"))
                .hasMessageContaining("uk_mall_foal_outbox_event");

            sql.executeUpdate("insert into mall_foal_reconcile_difference(difference_id,business_date,zone_id,difference_type,"
                + "order_no,snapshot_hash,status) values(1,date '2026-12-18','UTC','DELIVERY_MISSING','FOAL-1',"
                + "'ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff','MANUAL_REQUIRED')");
            assertThatThrownBy(() -> sql.executeUpdate("insert into mall_foal_reconcile_difference(difference_id,business_date,zone_id,"
                + "difference_type,order_no,snapshot_hash,status) values(2,date '2026-12-18','UTC','DELIVERY_MISSING','FOAL-1',"
                + "'ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff','MANUAL_REQUIRED')"))
                .hasMessageContaining("uk_mall_foal_reconcile_snapshot");

            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script("ry-mall-foal-channel-rollback.sql")));
            assertThat(connection.getMetaData().getTables(null, null, "mall_foal_%", null).next()).isFalse();
        }
    }

    @Test
    void mysqlIncrementAndRollbackAlsoExecuteInH2MysqlMode() throws Exception {
        try (Connection connection = DriverManager.getConnection(MYSQL_URL, "sa", ""); Statement sql = connection.createStatement()) {
            sql.execute("drop all objects");
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script("", "ry-mall-foal-channel.sql")));
            assertThat(connection.getMetaData().getTables(null, null, "mall_foal_reconcile_difference", null).next()).isTrue();
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script("", "ry-mall-foal-channel-rollback.sql")));
            assertThat(connection.getMetaData().getTables(null, null, "mall_foal_%", null).next()).isFalse();
        }
    }

    private static Path script(String name) {
        return script("postgres", name);
    }

    private static Path script(String directory, String name) {
        Path current = Path.of("").toAbsolutePath();
        for (int i = 0; i < 6; i++) {
            Path candidate = current.resolve("script/sql").resolve(directory).resolve(name);
            if (Files.exists(candidate)) {
                return candidate;
            }
            candidate = current.resolve("script/sql/legacy").resolve(directory).resolve(name);
            if (Files.exists(candidate)) {
                return candidate;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("FOAL migration script not found: " + name);
    }
}
