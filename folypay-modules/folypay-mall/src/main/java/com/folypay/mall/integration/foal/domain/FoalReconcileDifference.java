package com.folypay.mall.integration.foal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/** 按业务日保存的 FOAL 对账差异与恢复证据。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_foal_reconcile_difference")
public class FoalReconcileDifference extends BaseEntity {
    @TableId(value = "difference_id", type = IdType.ASSIGN_ID)
    private Long differenceId;
    private LocalDate businessDate;
    private String zoneId;
    private String differenceType;
    private String orderNo;
    private String externalEvidence;
    private String snapshotHash;
    private String status;
    private String resolution;
    private String operatorName;
    private String recoveryRequestId;
}
