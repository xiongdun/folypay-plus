package org.dromara.common.mcp.core;

import io.modelcontextprotocol.spec.McpSchema;

import java.util.List;

/**
 * MCP 资源读取结果。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public record McpResourceReadResult(
    String serverName,
    List<McpSchema.ResourceContents> contents
) {

    /**
     * of
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public static McpResourceReadResult of(String serverName, McpSchema.ReadResourceResult result) {
        return new McpResourceReadResult(serverName, result.contents());
    }
}
