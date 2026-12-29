package com.folypay.mcpdb.ops;

/**
 * 运维工具执行失败异常
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class OpsExecutionException extends RuntimeException {

    /**
     * 构造执行失败异常
     *
     * @param message 失败原因
     * @author xiongdun
     * @since 2026/12/29
     */
    public OpsExecutionException(String message) {
        super(message);
    }

    /**
     * 构造执行失败异常
     *
     * @param message 失败原因
     * @param cause   原始异常
     * @author xiongdun
     * @since 2026/12/29
     */
    public OpsExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
