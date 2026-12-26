package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 风险处置类型，实际信贷动作由 credit 执行。
 */
@Getter
@AllArgsConstructor
public enum ActionType {

    /** 持续观察 */
    OBSERVE("OBSERVE", "观察"),
    /** 人工核查 */
    MANUAL_CHECK("MANUAL_CHECK", "人工核查"),
    /** 提高额度 */
    INCREASE_LIMIT("INCREASE_LIMIT", "提高额度"),
    /** 降低额度 */
    REDUCE_LIMIT("REDUCE_LIMIT", "降低额度"),
    /** 冻结额度 */
    FREEZE("FREEZE", "冻结额度"),
    /** 解冻额度 */
    UNFREEZE("UNFREEZE", "解冻额度"),
    /** 催收建议 */
    COLLECTION("COLLECTION", "催收建议");

    /** 类型编码，与数据库及字典值一致 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
