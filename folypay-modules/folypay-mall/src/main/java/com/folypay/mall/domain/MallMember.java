package com.folypay.mall.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 客户商城偏好表 mall_member
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_member")
public class MallMember extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "member_id")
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

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;
}
