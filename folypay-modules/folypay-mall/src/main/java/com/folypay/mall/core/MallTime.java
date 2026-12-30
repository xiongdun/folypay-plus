package com.folypay.mall.core;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 商城业务时间:促销活动起止、订单处理等业务时间统一按墨西哥城时间记录
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public final class MallTime {

    /**
     * 商城业务时间使用的时区(墨西哥城时间)
     */
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Mexico_City");

    private MallTime() {
    }

    /**
     * 当前墨西哥城时间
     *
     * @return 当前业务时间
     */
    public static LocalDateTime now() {
        return LocalDateTime.now(BUSINESS_ZONE);
    }

    /**
     * 将业务时间转换为绝对时间戳，供跨时区客户端比较过期时间。
     *
     * @param businessTime 墨西哥城本地业务时间
     * @return 毫秒时间戳
     */
    public static long toEpochMilli(LocalDateTime businessTime) {
        return businessTime.atZone(BUSINESS_ZONE).toInstant().toEpochMilli();
    }

}
