package com.folypay.common.excel.annotation;

import com.folypay.common.excel.core.ExcelOptionsProvider;

import java.lang.annotation.*;

/**
 * Excel动态下拉选项注解
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
public @interface ExcelDynamicOptions {

    /**
     * 提供者类全限定名
     * 实现com.folypay.common.excel.service.ExcelOptionsProvider实现类接口
     */
    Class<? extends ExcelOptionsProvider> providerClass();
}
