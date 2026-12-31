package com.folypay.risk.core.decision;

import com.folypay.common.encrypt.utils.EncryptUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 冻结变量集的共享执行计划。负载只包含定义和版本元数据，不包含任何客户变量值。
 */
public record DecisionVariablePlan(
    Long variableSetId,
    String variableSetVersion,
    String artifactHash,
    List<Item> items,
    List<Version> versions
) {

    public DecisionVariablePlan {
        items = items == null ? List.of() : List.copyOf(items);
        versions = versions == null ? List.of() : List.copyOf(versions);
    }

    /** 计算排除自身哈希字段后的稳定制品摘要。 */
    public String computeArtifactHash(JsonMapper jsonMapper) {
        DecisionVariablePlan content = new DecisionVariablePlan(variableSetId, variableSetVersion, "", items, versions);
        return EncryptUtils.encryptBySha256(jsonMapper.writeValueAsString(content));
    }

    /** 变量集条目冻结指针。 */
    public record Item(String variableCode, Long variableVersionId, String variableVersion,
                       String requiredFlag, String missingPolicy) {
    }

    /** 变量版本计算口径元数据，AST 在实例本地按需对象化。 */
    public record Version(Long variableVersionId, String versionNo, String sourceType, String sourceCode,
                          String dataType, String calcLogic, String versionStatus,
                          LocalDateTime effectiveTime, LocalDateTime expireTime) {
    }
}
