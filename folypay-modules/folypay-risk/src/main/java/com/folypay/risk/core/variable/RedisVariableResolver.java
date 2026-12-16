package com.folypay.risk.core.variable;

import com.folypay.common.redis.utils.RedisUtils;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;

import java.util.Map;

/**
 * Redis 近线变量解析器；缓存键始终包含决策开始时固定的数据版本。
 */
public final class RedisVariableResolver implements VariableResolver {

    @Override
    public VariableSource source() {
        return VariableSource.REDIS;
    }

    @Override
    public ResolvedVariable resolve(VariableDefinition definition, VariableResolutionContext context,
                                    Map<String, ResolvedVariable> resolved) {
        String key = cacheKey(definition, context);
        try {
            VariableSnapshot snapshot = RedisUtils.getCacheObject(key);
            return ResolvedVariable.from(definition, snapshot);
        } catch (VariableResolutionException exception) {
            return ResolvedVariable.missing(definition, exception.getMissingReason(), null, null);
        } catch (RuntimeException exception) {
            return ResolvedVariable.missing(definition, MissingReason.SOURCE_UNAVAILABLE, null, null);
        }
    }

    /**
     * 返回本次执行唯一允许读取的版本化缓存键。
     */
    public String cacheKey(VariableDefinition definition, VariableResolutionContext context) {
        return "risk:variable:" + context.dataVersion() + ':' + definition.sourceCode() + ':'
            + context.subjectKey();
    }
}
