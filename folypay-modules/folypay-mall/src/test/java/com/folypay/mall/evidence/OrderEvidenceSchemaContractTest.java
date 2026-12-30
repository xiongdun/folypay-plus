package com.folypay.mall.evidence;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 三种方言重建脚本与新权限种子保持同步的结构校验。 */
class OrderEvidenceSchemaContractTest {

    @Test
    void allDialectsContainAuditTableColumnsIndexesAndMenuPermission() throws Exception {
        Path root = repoRoot();
        for (String mallScript : List.of(
            "script/sql/mysql/8.4/03_polypay_plus_mall.sql",
            "script/sql/postgresql/13.6-14.2/03_polypay_plus_mall.sql",
            "script/sql/oracle/12c/03_polypay_plus_mall.sql")) {
            String sql = Files.readString(root.resolve(mallScript), StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
            assertTrue(sql.contains("create table \"order_evidence_access_audit\"")
                    || sql.contains("create table `order_evidence_access_audit`"),
                mallScript + " 缺少订单影像访问审计表");
            for (String column : List.of("audit_id", "actor_type", "actor_id", "store_id", "order_no", "category",
                "evidence_code", "action", "allowed", "reason", "request_id", "create_time")) {
                assertTrue(sql.contains("\"" + column + "\"") || sql.contains("`" + column + "`"),
                    mallScript + " 缺少列 " + column);
            }
            assertTrue(sql.contains("idx_order_evidence_audit_order") && sql.contains("idx_order_evidence_audit_actor"),
                mallScript + " 缺少审计索引");
        }
        for (String systemScript : List.of(
            "script/sql/mysql/8.4/01_polypay_plus_system.sql",
            "script/sql/postgresql/13.6-14.2/01_polypay_plus_system.sql",
            "script/sql/oracle/12c/01_polypay_plus_system.sql")) {
            String sql = Files.readString(root.resolve(systemScript), StandardCharsets.UTF_8);
            assertTrue(sql.contains("mall:order:evidence:query"), systemScript + " 缺少影像查询权限种子");
        }
    }

    private Path repoRoot() {
        Path current = Path.of("").toAbsolutePath();
        for (int i = 0; i < 6; i++) {
            if (Files.exists(current.resolve("script/sql"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("找不到仓库根目录");
    }
}
