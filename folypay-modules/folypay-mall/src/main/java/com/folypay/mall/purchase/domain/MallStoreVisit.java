package com.folypay.mall.purchase.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 员工核验或后续自助核验形成的到店事实。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_store_visit")
public class MallStoreVisit extends BaseEntity {

    /** 到店记录ID */
    @TableId(value = "visit_id")
    private Long visitId;
    /** 销售流程ID */
    private Long processId;
    /** 真实客户账号ID */
    private Long customerUserId;
    /** 实际到店门店ID */
    private Long storeId;
    /** 核验或接待员工ID */
    private Long employeeId;
    /** 消费的凭证ID */
    private Long passId;
    /** 核验方式 */
    private String arrivalMethod;
    /** 核验请求号 */
    private String verifyRequestId;
    /** 到店确认时间 */
    private LocalDateTime arrivedAt;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
