package com.folypay.credit.admin;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 在 H2 测试库实际执行菜单/字典脚本，并核对菜单 key、前端组件/懒加载详情路由和后端权限标识一致。
 */
class CreditAdminMenuConsistencyTest {

    private static final Pattern PERMISSION = Pattern.compile("credit:[a-z0-9:-]+");

    @Test
    void mysqlMenuScriptRunsInH2AndMatchesRoutesAndControllers() throws Exception {
        String script = Files.readString(projectPath("script/sql/legacy/ry-credit-admin-menu.sql"));
        Set<String> menuPermissions;
        Set<String> components;
        try (Connection connection = DriverManager.getConnection(
            "jdbc:h2:mem:credit_admin_menu;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
             Statement statement = connection.createStatement()) {
            createSystemTables(statement);
            for (String sql : statements(script)) {
                statement.execute(sql);
            }
            menuPermissions = new LinkedHashSet<>();
            components = new LinkedHashSet<>();
            try (ResultSet rows = statement.executeQuery(
                "select menu_id, menu_type, path, component, perms from sys_menu where menu_id between "
                    + "1763300000000000001 and 1763300000000000999")) {
                int menus = 0;
                while (rows.next()) {
                    menus++;
                    String type = rows.getString("menu_type");
                    String component = rows.getString("component");
                    String perms = rows.getString("perms");
                    if ("C".equals(type)) {
                        assertNotNull(component, "菜单组件不能为空:" + rows.getLong("menu_id"));
                        components.add(component);
                    }
                    if (perms != null && !perms.isBlank()) {
                        menuPermissions.add(perms);
                    }
                }
                assertTrue(menus >= 50, "应写入完整目录/页面/按钮，实际:" + menus);
            }
            assertEquals(4L, count(statement, "select count(*) from sys_dict_type where dict_id between "
                + "1763310000000000001 and 1763310000000000999"));
            assertEquals(23L, count(statement, "select count(*) from sys_dict_data where dict_code between "
                + "1763320000000000001 and 1763320000000000999"));
        }
        String riskControlMenu = Files.readString(projectPath("script/sql/legacy/ry-credit-risk-control-menu.sql"));
        menuPermissions.addAll(PERMISSION.matcher(riskControlMenu).results()
            .map(m -> m.group()).toList());
        assertTrue(components.contains("credit/product/index"));
        assertTrue(components.contains("credit/customer/index"));
        assertTrue(components.contains("credit/collection/index"));
        assertTrue(components.contains("credit/payment/index"));
        for (String component : components) {
            assertTrue(Files.isRegularFile(projectPath("plus-ui/src/views/" + component + ".vue")),
                "菜单组件不存在:" + component);
        }

        String router = Files.readString(projectPath("plus-ui/src/router/index.ts"));
        for (String detail : java.util.List.of(
            "credit/customer/detail.vue", "credit/intake/detail.vue", "credit/grant/detail.vue",
            "credit/line/detail.vue", "credit/loan/detail.vue", "credit/collection/detail.vue")) {
            assertTrue(router.contains("@/views/" + detail), "缺少懒加载详情路由:" + detail);
        }

        Set<String> adminControllerPermissions;
        try (Stream<Path> files = Files.list(projectPath(
            "folypay-modules/folypay-credit/src/main/java/com/folypay/credit/admin/controller"))) {
            adminControllerPermissions = files.filter(path -> path.toString().endsWith(".java"))
                .map(CreditAdminMenuConsistencyTest::permissionsIn)
                .flatMap(Set::stream).collect(Collectors.toCollection(LinkedHashSet::new));
        }
        adminControllerPermissions.addAll(permissionsIn(projectPath(
            "folypay-modules/folypay-credit/src/main/java/com/folypay/credit/controller/PaymentOrderController.java")));
        adminControllerPermissions.addAll(permissionsIn(projectPath(
            "folypay-modules/folypay-credit/src/main/java/com/folypay/credit/controller/PaymentReconciliationController.java")));
        assertEquals(menuPermissions, adminControllerPermissions,
            "菜单按钮权限应与后端 @SaCheckPermission 清单完全一致");

        for (String separation : java.util.List.of(
            "credit:customer:sensitive", "credit:intake:raw", "credit:grant:apply:approve",
            "credit:grant:line:adjust:request", "credit:grant:line:adjust:review",
            "credit:payment:order:recover", "credit:collection:claim", "credit:audit:trace",
            "credit:audit:evidence")) {
            assertTrue(menuPermissions.contains(separation), "权限分权缺失:" + separation);
        }
        assertFalse(menuPermissions.stream().anyMatch(p -> p.matches("(?i).*(force|updatestatus|setstatus).*")),
            "不得配置通用状态更新/强制成功权限");

        String postgres = Files.readString(projectPath("script/sql/legacy/postgres/postgres_ry_credit_admin_menu.sql"));
        assertEquals(new LinkedHashSet<>(PERMISSION.matcher(script).results().map(m -> m.group()).toList()),
            new LinkedHashSet<>(PERMISSION.matcher(postgres).results().map(m -> m.group()).toList()),
            "MySQL 与 PostgreSQL 菜单权限清单必须一致");
        assertTrue(Files.isRegularFile(projectPath("script/sql/legacy/ry-credit-admin-menu-rollback.sql")));
        assertTrue(Files.isRegularFile(projectPath("script/sql/legacy/postgres/postgres_ry_credit_admin_menu_rollback.sql")));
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
        return java.util.Arrays.stream(withoutComments.split(";"))
            .map(String::trim)
            .filter(sql -> !sql.isEmpty())
            .map(sql -> sql.replace("sysdate()", "now()"))
            .map(sql -> sql.replaceAll("(?is)\\s+on duplicate key update\\s+\\w+\\s*=\\s*\\w+\\s*$", ""))
            .toList();
    }

    private static Set<String> permissionsIn(Path path) {
        try {
            String source = Files.readString(path);
            Matcher matcher = Pattern.compile("@SaCheckPermission\\((.*?)\\)", Pattern.DOTALL).matcher(source);
            Set<String> result = new LinkedHashSet<>();
            while (matcher.find()) {
                result.addAll(PERMISSION.matcher(matcher.group(1)).results()
                    .map(m -> m.group()).toList());
            }
            return result;
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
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
