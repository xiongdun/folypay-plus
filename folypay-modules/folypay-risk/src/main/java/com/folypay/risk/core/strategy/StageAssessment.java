package com.folypay.risk.core.strategy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 策略单个执行阶段的局部结论与节点轨迹，用于处置明细与阶段结论投影。
 *
 * @param stage             阶段编码
 * @param verdict           阶段结论(PASS/MANUAL/SUPPLEMENT/WAITING_DATA/REJECT/SKIPPED)
 * @param reasonCodes       阶段内真实产生的原因码
 * @param riskScore         阶段内授信风险评分
 * @param fraudScore        阶段内反欺诈评分
 * @param executedNodeIds   阶段内实际执行节点
 * @param skippedNodeIds    因阶段门控未执行节点
 * @param gateBlockedNodes  阶段门控阻断的节点明细
 */
public record StageAssessment(
    String stage,
    String verdict,
    List<String> reasonCodes,
    BigDecimal riskScore,
    BigDecimal fraudScore,
    List<String> executedNodeIds,
    List<String> skippedNodeIds,
    List<Map<String, Object>> gateBlockedNodes
) {

    public StageAssessment {
        reasonCodes = reasonCodes == null ? List.of() : List.copyOf(reasonCodes);
        executedNodeIds = executedNodeIds == null ? List.of() : List.copyOf(executedNodeIds);
        skippedNodeIds = skippedNodeIds == null ? List.of() : List.copyOf(skippedNodeIds);
        gateBlockedNodes = gateBlockedNodes == null ? List.of() : copyMaps(gateBlockedNodes);
    }

    /** 展开为可写入处置 JSON 与响应扩展的阶段结论结构。 */
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("stage", stage);
        map.put("verdict", verdict);
        map.put("reasonCodes", reasonCodes);
        if (riskScore != null) {
            map.put("riskScore", riskScore);
        }
        if (fraudScore != null) {
            map.put("fraudScore", fraudScore);
        }
        map.put("executedNodeIds", executedNodeIds);
        map.put("skippedNodeIds", skippedNodeIds);
        if (!gateBlockedNodes.isEmpty()) {
            map.put("gateBlockedNodes", gateBlockedNodes);
        }
        return map;
    }

    private static List<Map<String, Object>> copyMaps(List<Map<String, Object>> source) {
        List<Map<String, Object>> result = new ArrayList<>(source.size());
        for (Map<String, Object> item : source) {
            result.add(item == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(item)));
        }
        return List.copyOf(result);
    }
}
