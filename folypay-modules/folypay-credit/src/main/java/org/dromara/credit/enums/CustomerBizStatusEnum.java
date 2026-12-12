package org.dromara.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 客户状态
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum CustomerBizStatusEnum {

    /** 潜在 */
    POTENTIAL("POTENTIAL", "潜在"),
    /** 正常 */
    NORMAL("NORMAL", "正常"),
    /** 冻结 */
    FROZEN("FROZEN", "冻结"),
    /** 黑名单 */
    BLACKLIST("BLACKLIST", "黑名单"),
    /** 注销 */
    CANCELED("CANCELED", "注销");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}
