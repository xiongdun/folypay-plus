package org.dromara.common.liteflow.core;

/**
 * LiteFlow 失败提示提供者。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface FailMessageProvider {

    /**
     * 获取公共失败节点抛出的业务提示。
     *
     * @return 失败提示
     */
    String getFailMessage();

}
