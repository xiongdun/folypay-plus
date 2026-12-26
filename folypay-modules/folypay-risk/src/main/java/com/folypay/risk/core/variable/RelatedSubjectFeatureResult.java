package com.folypay.risk.core.variable;

import java.time.LocalDateTime;

/**
 * 跨申请与关联主体特征结果，区分新主体无历史的缺失语义与真实零值。
 */
public record RelatedSubjectFeatureResult(
    String subjectType,
    String subjectHash,
    boolean known,
    String qualityStatus,
    String missingReason,
    long applicationCount,
    long customerCount,
    LocalDateTime firstApplicationTime,
    LocalDateTime lastApplicationTime,
    long passCount,
    long rejectCount,
    long overdueCount,
    long fraudCount
) {

    /** 新主体在决策时点没有任何历史事实时的明确缺失结果。 */
    public static RelatedSubjectFeatureResult missing(String subjectType, String subjectHash) {
        return new RelatedSubjectFeatureResult(subjectType, subjectHash, false, "MISSING", "NO_HISTORY",
            0, 0, null, null, 0, 0, 0, 0);
    }
}
