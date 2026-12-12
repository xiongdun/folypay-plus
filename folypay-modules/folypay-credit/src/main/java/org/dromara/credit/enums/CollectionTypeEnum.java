package org.dromara.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 催收方式
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum CollectionTypeEnum {

    /** 短信 */
    SMS("SMS", "短信"),
    /** 电话 */
    CALL("CALL", "电话"),
    /** WhatsApp */
    WHATSAPP("WHATSAPP", "WhatsApp"),
    /** 邮件 */
    EMAIL("EMAIL", "邮件"),
    /** 外访 */
    FIELD("FIELD", "外访");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}
