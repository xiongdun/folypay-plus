package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 授权方式
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Getter
@AllArgsConstructor
public enum ConsentMethodEnum {

    /** 默示同意 */
    TACIT("TACIT", "默示", 0),
    /** 明示同意 */
    EXPRESS("EXPRESS", "明示", 1),
    /** 明示且书面同意 */
    EXPRESS_WRITTEN("EXPRESS_WRITTEN", "明示书面", 2);

    /** 状态编码 */
    private final String code;
    /** 中文描述 */
    private final String label;
    /** 同意强度, 数值越大要求越严 */
    private final int level;

    /**
     * 按编码查找授权方式
     *
     * @param code 编码
     * @return 对应的授权方式, 未匹配返回null
     */
    public static ConsentMethodEnum of(String code) {
        for (ConsentMethodEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    /**
     * 判断实际授权方式是否满足最低要求
     *
     * @param actual   实际授权方式编码
     * @param required 最低要求的授权方式编码
     * @return 满足返回true
     */
    public static boolean satisfies(String actual, String required) {
        ConsentMethodEnum actualMethod = of(actual);
        ConsentMethodEnum requiredMethod = of(required);
        return actualMethod != null && requiredMethod != null && actualMethod.level >= requiredMethod.level;
    }

}
