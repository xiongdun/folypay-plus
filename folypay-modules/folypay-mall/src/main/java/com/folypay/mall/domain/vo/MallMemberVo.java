package com.folypay.mall.domain.vo;

import com.folypay.mall.domain.MallMember;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 客户商城偏好视图对象 mall_member
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallMember.class)
public class MallMemberVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long memberId;

    /**
     * 客户账号ID
     */
    private Long userId;

    /**
     * 界面语言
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

    /**
     * 最近一次定位时间
     */
    private LocalDateTime lastLocateTime;
}
