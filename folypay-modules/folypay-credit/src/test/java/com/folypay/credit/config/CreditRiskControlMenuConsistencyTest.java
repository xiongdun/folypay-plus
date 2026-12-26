package com.folypay.credit.config;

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
 * 信贷风控增强页面菜单、按钮权限与字典脚本一致性测试：MySQL 脚本在 H2 实际执行，
 * 并核对产品风险配置、加验、催收分案覆盖及 MySQL/PostgreSQL 权限清单一致。
 */
class CreditRiskControlMenuConsistencyTest {

    private static final Pattern PERMISSION = Pattern.compile("credit:[a-z0-9:-]+");

    @Test
    void mysqlScriptRunsInH2AndCoversRequiredPagesAndDictionaries() throws Exception {
        String base = Files.readString(projectPath("script/sql/legacy/ry-credit-admin-menu.sql"));
        String script = Files.readString(projectPath("script/sql/legacy/ry-credit-risk-control-menu.sql"));
        Set<String> newPermissions = new LinkedHashSet<>();
        Set<String> components = new LinkedHashSet<>();
        try (Connection connection = DriverManager.getConnection(
            "jdbc:h2:mem:credit_risk_control_menu;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
             Statement statement = connection.createStatement()) {
            createSystemTables(statement);
            for (String sql : statements(base)) {
                statement.execute(sql);
            }
            Set<String> basePermissions = permissions(statement, "select perms from sys_menu where menu_id between "
                + "1763300000000000001 and 1763300000000000999");
            for (String sql : statements(script)) {
                statement.execute(sql);
            }
            try (Statement lookup = connection.createStatement();
                 ResultSet rows = statement.executeQuery(
                "select menu_id, parent_id, menu_type, component, perms from sys_menu where menu_id between "
                    + "1763500000000000001 and 1763500000000000999 order by menu_id")) {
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
                        assertTrue(component != null && component.startsWith("credit/"), "页面组件无效:" + menuId);
                        components.add(component);
                    } else {
                        assertEquals("F", type, "新页面外只允许按钮权限:" + menuId);
                        assertTrue(component == null || component.isBlank());
                    }
                    if (perms != null && !perms.isBlank()) {
                        assertTrue(newPermissions.add(perms), "权限标识重复:" + perms);
                    }
                }
                assertEquals(14, menus, "信贷风控增强菜单与按钮数量");
            }
            assertEquals(Set.of("credit/product-risk/index", "credit/verification/index"), components);
            assertEquals(1763300000000000080L, single(statement,
                "select distinct parent_id from sys_menu where menu_id in (1763500000000000031,"
                    + "1763500000000000032,1763500000000000033)"), "催收分案按钮应挂载到既有催收页面");
            assertTrue(newPermissions.containsAll(Set.of(
                "credit:product-risk:list", "credit:product-risk:query", "credit:product-risk:add",
                "credit:product-risk:edit", "credit:product-risk:approve", "credit:product-risk:activate",
                "credit:verification:list", "credit:verification:query", "credit:verification:start",
                "credit:verification:review", "credit:verification:cancel",
                "credit:collection:strategy", "credit:collection:reassign", "credit:collection:promise")));
            assertFalse(newPermissions.stream().anyMatch(basePermissions::contains), "新旧权限不得冲突");
            assertEquals(6L, count(statement, "select count(*) from sys_dict_type where dict_id between "
                + "1763510000000000001 and 1763510000000000999"));
            assertEquals(33L, count(statement, "select count(*) from sys_dict_data where dict_code between "
                + "1763520000000000001 and 1763520000000000999"));
            assertEquals(0L, count(statement, "select count(*) from sys_dict_data d where d.dict_code between "
                + "1763520000000000001 and 1763520000000000999 and not exists (select 1 from sys_dict_type t "
                + "where t.dict_type = d.dict_type)"));
        }

        String postgres = Files.readString(projectPath(
            "script/sql/legacy/postgres/postgres_ry_credit_risk_control_menu.sql"));
        assertEquals(newPermissions, new LinkedHashSet<>(PERMISSION.matcher(postgres).results()
            .map(m -> m.group()).collect(Collectors.toList())), "MySQL 与 PostgreSQL 信贷增强权限清单必须一致");
        assertTrue(Files.isRegularFile(projectPath("script/sql/legacy/ry-credit-risk-control-menu-rollback.sql")));
        assertTrue(Files.isRegularFile(projectPath(
            "script/sql/legacy/postgres/postgres_ry_credit_risk_control_menu_rollback.sql")));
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

    private static long single(Statement statement, String sql) throws Exception {
        try (ResultSet row = statement.executeQuery(sql)) {
            assertTrue(row.next());
            long value = row.getLong(1);
            assertFalse(row.next(), "查询应只返回一行");
            return value;
        }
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
