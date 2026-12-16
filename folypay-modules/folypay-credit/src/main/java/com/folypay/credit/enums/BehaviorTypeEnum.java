package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 行为数据类型
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Getter
@AllArgsConstructor
public enum BehaviorTypeEnum {

    /** 通讯录 */
    CONTACT_BOOK("CONTACT_BOOK", "通讯录", "PHONE"),
    /** 已装应用 */
    INSTALLED_APPS("INSTALLED_APPS", "已装应用", "PACKAGE"),
    /** 位置轨迹 */
    LOCATION_HISTORY("LOCATION_HISTORY", "位置轨迹", "LOCATION_GRID"),
    /** 通话记录 */
    CALL_LOG("CALL_LOG", "通话记录", "PHONE");

    /** 类型编码 */
    private final String code;
    /** 中文描述 */
    private final String label;
    /** 哈希索引的对象类型 */
    private final String hashType;

    /**
     * 按编码查找行为数据类型
     *
     * @param code 编码
     * @return 对应的行为数据类型, 未匹配返回null
     */
    public static BehaviorTypeEnum of(String code) {
        for (BehaviorTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

}
