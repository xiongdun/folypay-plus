package com.folypay.risk.core.strategy;

/**
 * 已批准策略级降级路径的制品异常，携带固定版本信息以便形成明确人工/等待数据证据。
 */
public class StrategyArtifactDegradeException extends RuntimeException {

    private final Long strategyId;
    private final Long releaseId;
    private final Long strategyVersionId;
    private final String strategyVersion;
    private final Long variableSetId;
    private final String variableSetVersion;
    private final String engineVersion;
    private final String artifactHash;
    private final String degradePath;
    private final String degradeCode;

    public StrategyArtifactDegradeException(Long strategyId, Long releaseId, Long strategyVersionId,
                                            String strategyVersion, Long variableSetId, String variableSetVersion,
                                            String engineVersion, String artifactHash, String degradePath,
                                            String degradeCode, String reason) {
        super(reason);
        this.strategyId = strategyId;
        this.releaseId = releaseId;
        this.strategyVersionId = strategyVersionId;
        this.strategyVersion = strategyVersion;
        this.variableSetId = variableSetId;
        this.variableSetVersion = variableSetVersion;
        this.engineVersion = engineVersion;
        this.artifactHash = artifactHash;
        this.degradePath = degradePath;
        this.degradeCode = degradeCode;
    }

    public Long strategyId() { return strategyId; }
    public Long releaseId() { return releaseId; }
    public Long strategyVersionId() { return strategyVersionId; }
    public String strategyVersion() { return strategyVersion; }
    public Long variableSetId() { return variableSetId; }
    public String variableSetVersion() { return variableSetVersion; }
    public String engineVersion() { return engineVersion; }
    public String artifactHash() { return artifactHash; }
    public String degradePath() { return degradePath; }
    public String degradeCode() { return degradeCode; }
}
