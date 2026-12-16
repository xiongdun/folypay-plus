package com.folypay.mall.domain.vo.app;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 对客门店视图对象(名称已按客户语言解析,带坐标查询时附带距离)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class AppStoreVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 门店ID
     */
    private Long storeId;

    /**
     * 门店名称(客户语言,缺失时为西班牙语)
     */
    private String name;

    /**
     * 联系电话
     */
    private String phone;

    /**
     * 即时通讯号码
     */
    private String whatsapp;

    /**
     * 营业时间
     */
    private String businessHours;

    /**
     * 州
     */
    private String state;

    /**
     * 市/区
     */
    private String municipality;

    /**
     * 社区
     */
    private String colonia;

    /**
     * 街道
     */
    private String street;

    /**
     * 门牌号(外)
     */
    private String numExterior;

    /**
     * 门牌号(内)
     */
    private String numInterior;

    /**
     * 邮编
     */
    private String postalCode;

    /**
     * 参考地标
     */
    private String addressReference;

    /**
     * 完整地址(西班牙语,按墨西哥地址习惯拼接)
     */
    private String fullAddress;

    /**
     * 纬度
     */
    private BigDecimal latitude;

    /**
     * 经度
     */
    private BigDecimal longitude;

    /**
     * 适用增值税率(百分比)
     */
    private BigDecimal ivaRate;

    /**
     * 是否支持到店自提(0否 1是)
     */
    private String supportPickup;

    /**
     * 距客户的直线距离(公里),未提供坐标时为空
     */
    private BigDecimal distanceKm;
}
