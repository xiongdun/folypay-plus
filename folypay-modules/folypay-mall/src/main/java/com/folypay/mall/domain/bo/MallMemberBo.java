package com.folypay.mall.domain.bo;

import com.folypay.mall.domain.MallMember;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 客户商城偏好业务对象 mall_member
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallMember.class, reverseConvertGenerate = false)
public class MallMemberBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 界面语言(es西班牙语 zh中文 en英文)
     */
    private String lang;

    /**
     * 常用门店ID
     */
    private Long defaultStoreId;

    /**
     * 最近一次定位纬度
     */
    private BigDecimal lastLatitude;

    /**
     * 最近一次定位经度
     */
    private BigDecimal lastLongitude;
}
