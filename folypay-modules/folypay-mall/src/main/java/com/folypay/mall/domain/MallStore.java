package com.folypay.mall.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 门店表 mall_store
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_store")
public class MallStore extends BaseEntity {

    /**
     * 门店ID
     */
    @TableId(value = "store_id")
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
     * 状态(ENABLE启用 DISABLE停用)
     */
    private String status;

    /**
     * 显示顺序
     */
    private Integer sortOrder;

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;
}
