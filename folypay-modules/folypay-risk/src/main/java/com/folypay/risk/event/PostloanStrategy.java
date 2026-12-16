package com.folypay.risk.event;

import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** 默认贷后策略 POSTLOAN_V1：以行为评分、逾期和失联信号确定预警等级。 */
@Component
public class PostloanStrategy {

    public static final String VERSION = "POSTLOAN_V1";

    /** 计算不可变策略评估结果。 */
    public Assessment assess(RiskEvent event, RiskBehaviorView view) {
        BigDecimal behaviorScore = view.getBehaviorScore() == null ? BigDecimal.valueOf(1000) : view.getBehaviorScore();
        int risk = BigDecimal.valueOf(1000).subtract(behaviorScore).intValue();
        if ("OVERDUE".equals(event.getEventType())) {
            risk += 50;
        }
        String collectionResult = null;
        if (event.getPayloadData() != null && event.getPayloadData().contains("LOST_CONTACT")) {
            collectionResult = "LOST_CONTACT";
            risk = Math.max(risk, 650);
        }
        risk = Math.max(0, Math.min(1000, risk));
        String level = risk >= 600 ? "CRITICAL" : risk >= 300 ? "HIGH" : risk >= 100 ? "MEDIUM" : "LOW";
        return new Assessment(level, behaviorScore.setScale(2, RoundingMode.HALF_UP),
            BigDecimal.valueOf(risk).setScale(2, RoundingMode.HALF_UP),
            collectionResult == null ? event.getEventType() + "命中" + VERSION : "催收失联命中" + VERSION);
    }

    /** 预警等级、行为分、风险分和原因。 */
    public record Assessment(String level, BigDecimal behaviorScore, BigDecimal riskScore, String reason) {
    }
}
