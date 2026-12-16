package com.folypay.mall;

import com.folypay.mall.core.GeoCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 经纬度直线距离计算单元测试
 *
 * @author xiongdun
 * @since 2026/12/13
 */
class GeoCalculatorTest {

    @Test
    void testDistance_SamePoint_IsZero() {
        BigDecimal distance = GeoCalculator.distanceKm(
            new BigDecimal("19.4326"), new BigDecimal("-99.1332"),
            new BigDecimal("19.4326"), new BigDecimal("-99.1332"));
        assertEquals(0, distance.compareTo(BigDecimal.ZERO));
    }

    @Test
    void testDistance_OneDegreeLatitude_About111Km() {
        BigDecimal distance = GeoCalculator.distanceKm(
            new BigDecimal("19.0000"), new BigDecimal("-99.0000"),
            new BigDecimal("20.0000"), new BigDecimal("-99.0000"));
        assertTrue(distance.doubleValue() > 110 && distance.doubleValue() < 112,
            "纬度相差一度的距离应约为 111 公里,实际为 " + distance);
        assertEquals(2, distance.scale());
    }

    @Test
    void testDistance_IsSymmetric() {
        BigDecimal forward = GeoCalculator.distanceKm(
            new BigDecimal("19.4326"), new BigDecimal("-99.1332"),
            new BigDecimal("20.6597"), new BigDecimal("-103.3496"));
        BigDecimal backward = GeoCalculator.distanceKm(
            new BigDecimal("20.6597"), new BigDecimal("-103.3496"),
            new BigDecimal("19.4326"), new BigDecimal("-99.1332"));
        assertEquals(0, forward.compareTo(backward));
    }

}
