package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 授信业务状态
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum GrantBizStatusEnum {

    /** 申请中 */
    APPLYING("APPLYING", "申请中"),
    /** 已拒绝 */
    REJECTED("REJECTED", "已拒绝"),
    /** 已核准，待客户接受当前方案 */
    APPROVED_PENDING("APPROVED_PENDING", "已核准待接受"),
    /** 客户已接受，待签署对应合同 */
    PENDING_SIGN("PENDING_SIGN", "待签署"),
    /** 已生效 */
    EFFECTIVE("EFFECTIVE", "已生效"),
    /** 已到期 */
    EXPIRED("EXPIRED", "已到期"),
    /** 已失效 */
    INVALID("INVALID", "已失效"),
    /** 待完成风险加验 */
    PENDING_STEP_UP("PENDING_STEP_UP", "待加验"),
    /** 延迟放款待生效 */
    DELAYED("DELAYED", "延迟放款"),
    /** 低额试放待确认 */
    TRIAL_PENDING("TRIAL_PENDING", "低额试放"),
    /** 降额方案待确认 */
    REDUCED_PENDING("REDUCED_PENDING", "降额核准"),
    /** 缩期方案待确认 */
    SHORTENED_PENDING("SHORTENED_PENDING", "缩期核准"),
    /** 首付调整方案待确认 */
    DOWN_PAYMENT_PENDING("DOWN_PAYMENT_PENDING", "首付调整核准");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}
