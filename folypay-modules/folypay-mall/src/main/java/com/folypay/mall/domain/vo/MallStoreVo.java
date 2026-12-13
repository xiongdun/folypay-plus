package com.folypay.mall.domain.vo;

import com.folypay.mall.domain.MallStore;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 门店视图对象 mall_store
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallStore.class)
public class MallStoreVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 门店ID
     */
    private Long storeId;

    /**
     * 西班牙语门店名
     */
    private String nameEs;

    /**
     * 中文门店名
     */
    private String nameZh;

    /**
     * 英文门店名
     */
    private String nameEn;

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
     * 状态
     */
    private String status;

    /**
     * 显示顺序
     */
    private Integer sortOrder;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
