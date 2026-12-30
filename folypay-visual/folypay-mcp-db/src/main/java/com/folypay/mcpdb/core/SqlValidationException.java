package com.folypay.mcpdb.core;

/**
 * SQL 校验异常
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class SqlValidationException extends RuntimeException {

    /**
     * 构造异常
     *
     * @param message 拒绝原因
     * @author xiongdun
     * @since 2026/12/29
     */
    public SqlValidationException(String message) {
        super(message);
    }
}
