package org.dromara.gateway.filter.support;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.util.*;

/**
 * 可追加请求头的包装类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public class MutableHttpServletRequest extends HttpServletRequestWrapper {

    private final Map<String, String> customHeaders = new LinkedHashMap<>();

    /**
     * mutable http servlet request
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public MutableHttpServletRequest(HttpServletRequest request) {
        super(request);
    }

    /**
     * put header
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public void putHeader(String name, String value) {
        customHeaders.put(name, value);
    }

    /**
     * get header
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String getHeader(String name) {
        String value = customHeaders.get(name);
        return value != null ? value : super.getHeader(name);
    }

    /**
     * get headers
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Enumeration<String> getHeaders(String name) {
        String value = customHeaders.get(name);
        if (value != null) {
            return Collections.enumeration(Collections.singletonList(value));
        }
        return super.getHeaders(name);
    }

    /**
     * get header names
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Enumeration<String> getHeaderNames() {
        Set<String> names = new LinkedHashSet<>();
        Enumeration<String> headerNames = super.getHeaderNames();
        while (headerNames.hasMoreElements()) {
            names.add(headerNames.nextElement());
        }
        names.addAll(customHeaders.keySet());
        return new Vector<>(names).elements();
    }
}
