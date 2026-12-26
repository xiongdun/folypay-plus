package com.folypay.risk.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 风控增强页面菜单、按钮权限与字典脚本一致性测试：MySQL 脚本在 H2 实际执行，
 * 并核对页面覆盖、权限唯一性、父子关系、字典引用及 MySQL/PostgreSQL 权限清单一致。
 */
class RiskControlMenuConsistencyTest {

    private static final Pattern PERMISSION = Pattern.compile("risk:[a-z0-9:]+");

    @Test
    void mysqlScriptRunsInH2AndCoversRequiredPagesAndDictionaries() throws Exception {
        String base = Files.readString(projectPath("script/sql/legacy/ry-risk-menu.sql"));
        String script = Files.readString(projectPath("script/sql/legacy/ry-risk-control-menu.sql"));
        Set<String> newPermissions = new LinkedHashSet<>();
        Set<String> components = new LinkedHashSet<>();
        try (Connection connection = DriverManager.getConnection(
            "jdbc:h2:mem:risk_control_menu;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
             Statement statement = connection.createStatement()) {
            createSystemTables(statement);
            for (String sql : statements(base)) {
                statement.execute(sql);
            }
            Set<String> basePermissions = permissions(statement, "select perms from sys_menu where menu_id between "
                + "1762900000000000001 and 1762900000000000999");
            for (String sql : statements(script)) {
                statement.execute(sql);
            }
            try (Statement lookup = connection.createStatement();
                 ResultSet rows = statement.executeQuery(
                "select menu_id, parent_id, menu_type, path, component, perms from sys_menu where menu_id between "
                    + "1763400000000000001 and 1763400000000000999 order by menu_id")) {
                int menus = 0;
                while (rows.next()) {
                    menus++;
                    long menuId = rows.getLong("menu_id");
                    long parentId = rows.getLong("parent_id");
                    assertTrue(exists(lookup, parentId), "父菜单不存在:" + menuId);
                    String type = rows.getString("menu_type");
                    String component = rows.getString("component");
                    String perms = rows.getString("perms");
                    if ("C".equals(type)) {
                        assertTrue(component != null && component.startsWith("risk/"), "页面组件无效:" + menuId);
                        components.add(component);
                    } else {
                        assertEquals("F", type, "新页面外只允许按钮权限:" + menuId);
                        assertTrue(component == null || component.isBlank());
                    }
                    if (perms != null && !perms.isBlank()) {
                        assertTrue(newPermissions.add(perms), "权限标识重复:" + perms);
                    }
                }
                assertEquals(24, menus, "风险增强菜单与按钮数量");
            }
            assertEquals(Set.of("risk/fraud/index", "risk/blacklist/index", "risk/operations/index",
                    "risk/sample-label/index", "risk/model-monitor/index"), components);
            assertTrue(newPermissions.containsAll(Set.of(
                "risk:fraud:list", "risk:fraud:query", "risk:fraud:config", "risk:fraud:evidence", "risk:fraud:review",
                "risk:blacklist:list", "risk:blacklist:query", "risk:blacklist:import", "risk:blacklist:score",
                "risk:blacklist:approve", "risk:blacklist:appeal",
                "risk:operations:list", "risk:operations:query", "risk:operations:experiment",
                "risk:operations:guardrail", "risk:operations:replay",
                "risk:sample:list", "risk:sample:query", "risk:sample:label", "risk:sample:export",
                "risk:monitor:list", "risk:monitor:query", "risk:monitor:alert", "risk:monitor:config")));
            assertFalse(newPermissions.stream().anyMatch(basePermissions::contains), "新旧权限不得冲突");
            assertEquals(6L, count(statement, "select count(*) from sys_dict_type where dict_id between "
                + "1763410000000000001 and 1763410000000000999"));
            assertEquals(36L, count(statement, "select count(*) from sys_dict_data where dict_code between "
                + "1763420000000000001 and 1763420000000000999"));
            assertEquals(0L, count(statement, "select count(*) from sys_dict_data d where d.dict_code between "
                + "1763420000000000001 and 1763420000000000999 and not exists (select 1 from sys_dict_type t "
                + "where t.dict_type = d.dict_type)"));
        }

        String postgres = Files.readString(projectPath(
            "script/sql/legacy/postgres/postgres_ry_risk_control_menu.sql"));
        assertEquals(newPermissions, new LinkedHashSet<>(PERMISSION.matcher(postgres).results()
            .map(m -> m.group()).collect(Collectors.toList())), "MySQL 与 PostgreSQL 风控增强权限清单必须一致");
        assertTrue(Files.isRegularFile(projectPath("script/sql/legacy/ry-risk-control-menu-rollback.sql")));
        assertTrue(Files.isRegularFile(projectPath(
            "script/sql/legacy/postgres/postgres_ry_risk_control_menu_rollback.sql")));
    }

    private static Set<String> permissions(Statement statement, String sql) throws Exception {
        Set<String> result = new LinkedHashSet<>();
        try (ResultSet rows = statement.executeQuery(sql)) {
            while (rows.next()) {
                String value = rows.getString(1);
                if (value != null && !value.isBlank()) {
                    result.add(value);
                }
            }
        }
        return result;
    }

    private static boolean exists(Statement statement, long menuId) throws Exception {
        try (ResultSet row = statement.executeQuery("select count(*) from sys_menu where menu_id = " + menuId)) {
            row.next();
            return row.getLong(1) > 0;
        }
    }

    private static void createSystemTables(Statement statement) throws Exception {
        statement.execute("create table sys_menu(menu_id bigint primary key, menu_name varchar(50), parent_id bigint,"
            + " order_num int, path varchar(200), component varchar(255), query_param varchar(255), is_frame char(1),"
            + " is_cache char(1), menu_type char(1), visible char(1), status char(1), perms varchar(100),"
            + " icon varchar(100), active_menu varchar(255), ext varchar(2000), create_dept bigint, create_by bigint,"
            + " create_time timestamp, update_by bigint, update_time timestamp, remark varchar(500))");
        statement.execute("create table sys_dict_type(dict_id bigint primary key, dict_name varchar(100),"
            + " dict_type varchar(100) unique, create_dept bigint, create_by bigint, create_time timestamp,"
            + " update_by bigint, update_time timestamp, remark varchar(500))");
        statement.execute("create table sys_dict_data(dict_code bigint primary key, dict_sort int, dict_label varchar(100),"
            + " dict_value varchar(100), dict_type varchar(100), css_class varchar(100), list_class varchar(100),"
            + " is_default char(1), create_dept bigint, create_by bigint, create_time timestamp, update_by bigint,"
            + " update_time timestamp, remark varchar(500))");
        statement.execute("create table sys_role_menu(role_id bigint, menu_id bigint, primary key(role_id, menu_id))");
    }

    private static long count(Statement statement, String sql) throws Exception {
        try (ResultSet row = statement.executeQuery(sql)) {
            row.next();
            return row.getLong(1);
        }
    }

    private static java.util.List<String> statements(String script) {
        String withoutComments = script.lines()
            .filter(line -> !line.trim().startsWith("--"))
            .collect(Collectors.joining("\n"));
        return Arrays.stream(withoutComments.split(";"))
            .map(String::trim)
            .filter(sql -> !sql.isEmpty())
            .map(sql -> sql.replace("sysdate()", "now()"))
            .map(sql -> sql.replaceAll("(?is)\\s+on duplicate key update\\s+\\w+\\s*=\\s*\\w+\\s*$", ""))
            .toList();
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
