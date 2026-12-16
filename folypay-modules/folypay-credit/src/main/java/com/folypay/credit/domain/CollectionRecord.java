package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.mybatis.core.domain.BaseEntity;

import java.time.LocalDateTime;

/**
 * 催收记录 collection_record
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("collection_record")
public class CollectionRecord extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "record_id")
    private Long recordId;

    /**
     * 关联用信合同ID
     */
    private Long loanContractId;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 逾期还款计划ID
     */
    private Long scheduleId;

    /**
     * 逾期天数
     */
    private Integer overdueDays;

    /**
     * 催收方式
     */
    private String collectionType;

    /**
     * 催收人/机构
     */
    private String collector;

    /**
     * 催收结果
     */
    private String collectionResult;

    /**
     * 承诺还款日
     */
    private LocalDateTime promiseDate;

    /**
     * 催收内容
     */
    private String content;

    /**
     * 附件(OSS)
     */
    private String attachmentUrl;

    /**
     * 下次跟进时间
     */
    private LocalDateTime nextFollowTime;

    /** risk 预警关联ID */
    private Long riskAlertId;

    /** risk 处置请求编号，同一建议仅生成一次催收记录 */
    private String riskActionRequestId;

    /**
     * 备注
     */
    private String remark;

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;

}
