package com.folypay.mall.enums;

import com.folypay.common.core.utils.StringUtils;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 商城内容语言
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Getter
@AllArgsConstructor
public enum LangEnum {

    /** 西班牙语(默认语言,内容缺失时的回落语言) */
    ES("es"),
    /** 中文 */
    ZH("zh"),
    /** 英文 */
    EN("en");

    /** 语言编码 */
    private final String code;

    /**
     * 按语言编码匹配, 未匹配或为空时返回默认的西班牙语
     *
     * @param code 语言编码
     * @return 语言
     */
    public static LangEnum of(String code) {
        if (StringUtils.isBlank(code)) {
            return ES;
        }
        return Arrays.stream(values()).filter(item -> item.code.equalsIgnoreCase(code.trim())).findFirst().orElse(ES);
    }
}
