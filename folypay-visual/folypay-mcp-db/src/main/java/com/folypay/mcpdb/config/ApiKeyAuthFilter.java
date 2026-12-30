package com.folypay.mcpdb.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * MCP 端点 API Key 鉴权过滤器
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class ApiKeyAuthFilter extends OncePerRequestFilter {

    /**
     * 鉴权请求头名称
     */
    public static final String API_KEY_HEADER = "X-API-Key";

    private static final String UNAUTHORIZED_BODY = "{\"code\":401,\"message\":\"Invalid or missing API key\"}";

    private final byte[] apiKey;

    /**
     * 构造过滤器
     *
     * @param apiKey 配置的 API Key
     * @author xiongdun
     * @since 2026/12/29
     */
    public ApiKeyAuthFilter(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("MCP API Key 未配置，请设置 folypay.mcp.api-key（环境变量 MCP_DB_API_KEY）");
        }
        this.apiKey = apiKey.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * 校验请求头中的 API Key
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {
        String provided = request.getHeader(API_KEY_HEADER);
        if (provided != null && MessageDigest.isEqual(apiKey, provided.getBytes(StandardCharsets.UTF_8))) {
            filterChain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(UNAUTHORIZED_BODY);
    }
}
