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
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 贷后策略生命周期增量脚本在 MySQL/PostgreSQL 兼容模式执行并可重复迁移。 */
class PostloanStrategyAdminSchemaTest {

    @Test
    void mysqlMigrationAndRollbackRoundTrip() throws Exception {
        verify("script/sql/legacy/ry-risk-postloan-strategy-lifecycle.sql",
            "script/sql/legacy/ry-risk-postloan-strategy-lifecycle-rollback.sql",
            "jdbc:h2:mem:risk_postloan_mysql;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    }

    @Test
    void postgresMigrationAndRollbackRoundTrip() throws Exception {
        verify("script/sql/legacy/postgres/ry-risk-postloan-strategy-lifecycle.sql",
            "script/sql/legacy/postgres/ry-risk-postloan-strategy-lifecycle-rollback.sql",
            "jdbc:h2:mem:risk_postloan_pg;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    }

    @Test
    void menuPermissionsAndDictionariesExistWithoutRoleGrant() throws Exception {
        for (String path : List.of("script/sql/legacy/ry-risk-postloan-strategy-admin.sql",
            "script/sql/legacy/postgres/ry-risk-postloan-strategy-admin.sql")) {
            String sql = Files.readString(projectPath(path));
            for (String permission : List.of("risk:postloan:list", "risk:postloan:query", "risk:postloan:add",
                "risk:postloan:approve", "risk:postloan:publish", "risk:postloan:rollback", "risk:postloan:observation")) {
                assertTrue(sql.contains(permission), path + " missing " + permission);
            }
            for (String dict : List.of("risk_postloan_status", "risk_postloan_mode", "risk_postloan_level",
                "risk_postloan_action")) {
                assertTrue(sql.contains(dict), path + " missing " + dict);
            }
            assertTrue(sql.contains("1763600000000000001"), path + " 必须使用新的无冲突菜单编号段");
            assertTrue(sql.contains("1763610000000000001"), path + " 必须使用新的无冲突字典类型编号段");
            assertTrue(sql.contains("1763620000000000001"), path + " 必须使用新的无冲突字典项编号段");
            assertTrue(sql.contains("perms = 'risk:postloan:list'"), path + " 清理旧菜单时必须按权限精确限定");
            assertFalse(sql.toLowerCase().matches("(?s).*insert\\s+(ignore\\s+)?into\\s+sys_role_menu\\s*\\([^)]*\\)\\s*values.*"),
                "不得向普通角色默认授权；只允许迁移旧贷后菜单已有授权");
        }
    }

    private void verify(String migrationPath, String rollbackPath, String url) throws Exception {
        String migration = Files.readString(projectPath(migrationPath));
        String rollback = Files.readString(projectPath(rollbackPath));
        try (Connection connection = DriverManager.getConnection(url, "sa", ""); Statement statement = connection.createStatement()) {
            execute(statement, migration);
            assertTrue(tableExists(connection));
            execute(statement, rollback);
            assertFalse(tableExists(connection));
            execute(statement, migration);
            assertTrue(tableExists(connection));
        }
    }

    private boolean tableExists(Connection connection) throws Exception {
        try (ResultSet result = connection.getMetaData().getTables(null, null, "risk_postloan_strategy_lifecycle", new String[]{"TABLE"})) {
            return result.next();
        }
    }

    private void execute(Statement statement, String script) throws Exception {
        String sql = Arrays.stream(script.split("\\R")).filter(line -> !line.stripLeading().startsWith("--"))
            .collect(Collectors.joining("\n"));
        for (String item : sql.split(";")) {
            if (!item.isBlank()) {
                statement.execute(item.trim());
            }
        }
    }

    private Path projectPath(String relative) {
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
