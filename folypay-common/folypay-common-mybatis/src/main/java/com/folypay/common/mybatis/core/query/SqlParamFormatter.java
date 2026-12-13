package com.folypay.common.mybatis.core.query;

/**
 * SQL 参数格式化器。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@FunctionalInterface
public interface SqlParamFormatter {

    /**
     * 格式化 SQL 参数。
     *
     * @param value 参数值
     * @return MyBatis 参数占位符
     */
    String format(Object value);

}
