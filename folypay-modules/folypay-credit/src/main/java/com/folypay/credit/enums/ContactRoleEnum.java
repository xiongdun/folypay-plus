package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 联系人类别
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Getter
@AllArgsConstructor
public enum ContactRoleEnum {

    /** 推荐人 */
    PERSONAL_REFERENCE("PERSONAL_REFERENCE", "推荐人"),
    /** 配偶 */
    SPOUSE("SPOUSE", "配偶");

    /** 状态编码 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
