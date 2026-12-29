package com.folypay.mcpdb.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SqlGuard 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("SQL 只读守卫")
class SqlGuardTest {

    private final SqlGuard sqlGuard = new SqlGuard();

    @Test
    @DisplayName("允许单条 SELECT 与 WITH 查询")
    void shouldAllowReadOnlySelect() {
        assertDoesNotThrow(() -> sqlGuard.validate("SELECT id, order_no FROM mall_order LIMIT 10"));
        assertDoesNotThrow(() -> sqlGuard.validate("SELECT id FROM mall_order WHERE status = 'PAID';"));
        assertDoesNotThrow(() -> sqlGuard.validate(
            "WITH t AS (SELECT id, status FROM mall_order) SELECT * FROM t WHERE status = 'PAID'"));
        assertDoesNotThrow(() -> sqlGuard.validate("SELECT 'sleep(1)' AS text, 'for update' AS demo"));
    }

    @Test
    @DisplayName("拒绝写操作与 DDL")
    void shouldRejectWriteAndDdl() {
        assertRejected("UPDATE mall_order SET status = 'PAID' WHERE id = 1", "只允许 SELECT");
        assertRejected("INSERT INTO mall_order(id) VALUES (1)", "只允许 SELECT");
        assertRejected("DELETE FROM mall_order WHERE id = 1", "只允许 SELECT");
        assertRejected("REPLACE INTO mall_order(id) VALUES (1)", "只允许 SELECT");
        assertRejected("CREATE TABLE demo(id INT)", "只允许 SELECT");
        assertRejected("ALTER TABLE mall_order ADD COLUMN demo INT", "只允许 SELECT");
        assertRejected("DROP TABLE mall_order", "只允许 SELECT");
        assertRejected("TRUNCATE TABLE mall_order", "只允许 SELECT");
    }

    @Test
    @DisplayName("拒绝多语句与危险语句")
    void shouldRejectMultipleStatementsAndDangerousSql() {
        assertRejected("SELECT 1; DELETE FROM mall_order", "只允许单条");
        assertRejected("SELECT * FROM mall_order INTO OUTFILE '/tmp/a.txt'", "INTO OUTFILE");
        assertRejected("SELECT * FROM mall_order INTO DUMPFILE '/tmp/a.bin'", "INTO OUTFILE");
        assertRejected("SELECT load_file('/etc/passwd')", "不允许调用函数: load_file");
        assertRejected("SELECT SLEEP(5)", "不允许调用函数: sleep");
        assertRejected("SELECT benchmark(1000000, MD5('a'))", "不允许调用函数: benchmark");
        assertRejected("SELECT GET_LOCK('lock', 10)", "不允许调用函数: get_lock");
        assertRejected("SELECT * FROM mall_order FOR UPDATE", "加锁");
        assertRejected("SELECT * FROM mall_order FOR /**/ UPDATE", "加锁");
        assertRejected("SELECT * FROM mall_order LOCK IN SHARE MODE", "加锁");
        assertRejected("SELECT * FROM mall_order PROCEDURE ANALYSE()", "PROCEDURE ANALYSE");
    }

    @Test
    @DisplayName("拒绝空 SQL 与非法 SQL")
    void shouldRejectBlankOrInvalidSql() {
        assertRejected("  ", "不能为空");
        assertRejected("SELEC FROM", "SQL 解析失败");
    }

    private void assertRejected(String sql, String expectedMessagePart) {
        SqlValidationException exception = assertThrows(SqlValidationException.class, () -> sqlGuard.validate(sql));
        assertTrue(exception.getMessage().contains(expectedMessagePart),
            "期望拒绝原因包含 [" + expectedMessagePart + "]，实际: " + exception.getMessage());
    }
}
