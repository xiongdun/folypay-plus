package org.dromara.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 还款渠道
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum RepayChannelEnum {

    /** SPEI转账 */
    SPEI("SPEI", "SPEI转账"),
    /** OXXO现金 */
    OXXO("OXXO", "OXXO现金"),
    /** 卡扣 */
    CARD("CARD", "卡扣"),
    /** 自动扣款 */
    DOMICILIACION("DOMICILIACION", "自动扣款");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}
