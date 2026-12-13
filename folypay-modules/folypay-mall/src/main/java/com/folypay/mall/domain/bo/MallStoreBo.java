package com.folypay.mall.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.mall.domain.MallStore;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * 门店业务对象 mall_store
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallStore.class, reverseConvertGenerate = false)
public class MallStoreBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 门店ID
     */
    @NotNull(message = "门店ID不能为空", groups = EditGroup.class)
    private Long storeId;

    /**
     * 西班牙语门店名
     */
    @NotBlank(message = "西班牙语门店名不能为空", groups = {AddGroup.class, EditGroup.class})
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
    @NotBlank(message = "州不能为空", groups = {AddGroup.class, EditGroup.class})
    private String state;

    /**
     * 市/区
     */
    @NotBlank(message = "市不能为空", groups = {AddGroup.class, EditGroup.class})
    private String municipality;

    /**
     * 社区
     */
    private String colonia;

    /**
     * 街道
     */
    @NotBlank(message = "街道不能为空", groups = {AddGroup.class, EditGroup.class})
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
    @NotNull(message = "纬度不能为空", groups = {AddGroup.class, EditGroup.class})
    @DecimalMin(value = "-90", message = "纬度须在-90至90之间", groups = {AddGroup.class, EditGroup.class})
    @DecimalMax(value = "90", message = "纬度须在-90至90之间", groups = {AddGroup.class, EditGroup.class})
    private BigDecimal latitude;

    /**
     * 经度
     */
    @NotNull(message = "经度不能为空", groups = {AddGroup.class, EditGroup.class})
    @DecimalMin(value = "-180", message = "经度须在-180至180之间", groups = {AddGroup.class, EditGroup.class})
    @DecimalMax(value = "180", message = "经度须在-180至180之间", groups = {AddGroup.class, EditGroup.class})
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
     * 备注
     */
    private String remark;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();
}
