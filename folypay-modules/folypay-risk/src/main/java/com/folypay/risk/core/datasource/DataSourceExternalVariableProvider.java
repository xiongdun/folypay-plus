package com.folypay.risk.core.datasource;

import com.folypay.risk.core.variable.ExternalVariableProvider;
import com.folypay.risk.core.variable.VariableDefinition;
import com.folypay.risk.core.variable.VariableResolutionContext;
import com.folypay.risk.core.variable.VariableSnapshot;
import com.folypay.risk.enums.MissingReason;

import java.util.Objects;
import java.util.function.BiFunction;

/**
 * 将受治理的数据源结果适配为外部变量，技术失败只形成明确缺失原因。
 */
public final class DataSourceExternalVariableProvider implements ExternalVariableProvider {

    private final DataSourceGateway gateway;
    private final DataSourceClient client;
    private final BiFunction<VariableDefinition, VariableResolutionContext, DataSourceCallRequest> requestFactory;

    public DataSourceExternalVariableProvider(
        DataSourceGateway gateway,
        DataSourceClient client,
        BiFunction<VariableDefinition, VariableResolutionContext, DataSourceCallRequest> requestFactory) {
        this.gateway = Objects.requireNonNull(gateway, "数据源网关不能为空");
        this.client = Objects.requireNonNull(client, "数据源客户端不能为空");
        this.requestFactory = Objects.requireNonNull(requestFactory, "数据源请求工厂不能为空");
    }

    @Override
    public VariableSnapshot fetch(VariableDefinition definition, VariableResolutionContext context) {
        DataSourceCallResult result = gateway.invoke(requestFactory.apply(definition, context), client);
        if (result.successful()) {
            DataSourceResponse response = result.response();
            MissingReason timeReason = response.availableTime().isAfter(context.decisionTime())
                ? MissingReason.FETCH_ERROR : MissingReason.NONE;
            if (timeReason != MissingReason.NONE) {
                return new VariableSnapshot(null, response.eventTime(), response.availableTime(), timeReason);
            }
            return VariableSnapshot.present(response.value(), response.eventTime(), response.availableTime());
        }
        MissingReason reason = switch (result.status()) {
            case BLOCKED -> MissingReason.NO_AUTH;
            case TIMEOUT -> MissingReason.TIMEOUT;
            case CIRCUIT_OPEN -> MissingReason.SOURCE_UNAVAILABLE;
            case FAIL -> MissingReason.FETCH_ERROR;
            case SUCCESS -> throw new IllegalStateException("成功状态已在上方处理");
        };
        return VariableSnapshot.missing(reason);
    }
}
