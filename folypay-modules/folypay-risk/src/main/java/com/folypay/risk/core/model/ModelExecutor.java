package com.folypay.risk.core.model;

/**
 * 模型执行器 SPI，隔离不同模型运行时的加载与推理实现。
 */
public interface ModelExecutor {

    /**
     * 返回执行器支持的模型类型。
     *
     * @return 模型类型编码
     */
    String supportedModelType();

    /**
     * 校验模型版本和制品后执行推理。
     *
     * @param request 模型执行请求
     * @return 带固定版本和解释明细的执行结果
     */
    ModelExecutionResult execute(ModelExecutionRequest request);
}
