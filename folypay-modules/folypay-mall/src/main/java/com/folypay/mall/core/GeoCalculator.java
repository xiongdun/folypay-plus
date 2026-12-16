package com.folypay.mall.core;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * 经纬度直线距离计算(球面半正矢公式)
 *
 * 仓库公共模块、业务模块与现有依赖中均无经纬度距离计算,因此在商城模块内实现
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public final class GeoCalculator {

    /**
     * 地球平均半径(公里)
     */
    private static final BigDecimal EARTH_RADIUS_KM = new BigDecimal("6371.0088");

    private GeoCalculator() {
    }

    /**
     * 计算两个经纬度坐标之间的球面直线距离
     *
     * @param lat1 起点纬度
     * @param lng1 起点经度
     * @param lat2 终点纬度
     * @param lng2 终点经度
     * @return 直线距离(公里),保留两位小数
     */
    public static BigDecimal distanceKm(BigDecimal lat1, BigDecimal lng1, BigDecimal lat2, BigDecimal lng2) {
        double latRad1 = Math.toRadians(lat1.doubleValue());
        double latRad2 = Math.toRadians(lat2.doubleValue());
        double dLat = latRad2 - latRad1;
        double dLng = Math.toRadians(lng2.doubleValue() - lng1.doubleValue());
        double a = Math.pow(Math.sin(dLat / 2), 2)
            + Math.cos(latRad1) * Math.cos(latRad2) * Math.pow(Math.sin(dLng / 2), 2);
        double distance = 2 * EARTH_RADIUS_KM.doubleValue() * Math.asin(Math.sqrt(a));
        return new BigDecimal(distance, new MathContext(10, RoundingMode.HALF_UP)).setScale(2, RoundingMode.HALF_UP);
    }

}
