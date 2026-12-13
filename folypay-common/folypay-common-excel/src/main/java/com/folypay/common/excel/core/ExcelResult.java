package com.folypay.common.excel.core;

import java.util.List;

/**
 * excel返回对象
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface ExcelResult<T> {

    /**
     * 对象列表
     */
    List<T> getList();

    /**
     * 错误列表
     */
    List<String> getErrorList();

    /**
     * 导入回执
     */
    String getAnalysis();
}
