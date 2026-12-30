package com.folypay.mcpdb.ops;

/**
 * 运维工具请求被拒绝异常
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class OpsRejectedException extends RuntimeException {

    /**
     * 构造拒绝异常
     *
     * @param message 拒绝原因
     * @author xiongdun
     * @since 2026/12/29
     */
    public OpsRejectedException(String message) {
        super(message);
    }
}
