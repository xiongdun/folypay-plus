package com.folypay.mcpdb.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * ApiKeyAuthFilter 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("MCP 端点 API Key 鉴权")
class ApiKeyAuthFilterTest {

    private final ApiKeyAuthFilter filter = new ApiKeyAuthFilter("test-key");

    @Test
    @DisplayName("缺少 API Key 返回 401 且不进入后续处理")
    void shouldRejectMissingKey() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    @DisplayName("错误 API Key 返回 401")
    void shouldRejectWrongKey() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
        request.addHeader(ApiKeyAuthFilter.API_KEY_HEADER, "wrong-key");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    @DisplayName("正确 API Key 放行")
    void shouldPassWithCorrectKey() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
        request.addHeader(ApiKeyAuthFilter.API_KEY_HEADER, "test-key");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        FilterChain targetChain = chain;

        filter.doFilter(request, response, targetChain);

        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }

    @Test
    @DisplayName("未配置 API Key 时构造失败")
    void shouldFailFastWithoutConfiguredKey() {
        assertThrows(IllegalStateException.class, () -> new ApiKeyAuthFilter(""));
        assertThrows(IllegalStateException.class, () -> new ApiKeyAuthFilter(null));
    }
}
