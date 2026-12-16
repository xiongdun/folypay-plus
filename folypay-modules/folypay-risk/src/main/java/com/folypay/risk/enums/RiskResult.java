package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 风险业务结果，与处理状态分开使用。
 */
@Getter
@AllArgsConstructor
public enum RiskResult {

    /** 风险通过 */
    PASS("PASS", "通过"),
    /** 风险拒绝 */
    REJECT("REJECT", "拒绝"),
    /** 转人工复审 */
    MANUAL("MANUAL", "人工复审"),
    /** 等待补充材料 */
    SUPPLEMENT("SUPPLEMENT", "补件");

    /** 结果编码，与数据库及字典值一致 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
