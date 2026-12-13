package org.dromara.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 流程状态
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum ProcessStatusEnum {

    /** 待处理 */
    PENDING("PENDING", "待处理"),
    /** 处理中 */
    PROCESSING("PROCESSING", "处理中"),
    /** 处理成功 */
    SUCCESS("SUCCESS", "处理成功"),
    /** 处理失败 */
    FAIL("FAIL", "处理失败"),
    /** 已撤销 */
    CANCELED("CANCELED", "已撤销");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}
