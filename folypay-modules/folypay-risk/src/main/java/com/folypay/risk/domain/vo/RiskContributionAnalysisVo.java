package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** 规则、名单、模型、变量贡献与冲突提示汇总。 */
@Data
public class RiskContributionAnalysisVo implements Serializable {
    private long decisionCount;
    private List<RuleContributionVo> rules = new ArrayList<>();
    private List<ListContributionVo> lists = new ArrayList<>();
    private List<ModelContributionVo> models = new ArrayList<>();
    private List<VariableContributionVo> variables = new ArrayList<>();
    private List<String> conflictHints = new ArrayList<>();
}
