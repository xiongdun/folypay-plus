package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CollectionRecord;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 催收记录视图对象 collection_record
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = CollectionRecord.class)
public class CollectionRecordVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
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

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    private Long riskAlertId;

    private String riskActionRequestId;

    private Long caseId;

    private String structuredResult;

    private String structuredPayload;

    private BigDecimal promiseAmount;

    private String contactChannel;

    private String receiptNo;

    /**
     * 真实来源：MANUAL_REGISTERED=人工登记；RISK_ACTION=风险处置触发；不伪造供应商回执。
     */
    private String recordSource;

    /**
     * 渠道结果：MANUAL_REGISTERED/NOT_APPLICABLE；当前未接入发送渠道时不展示发送成功。
     */
    private String deliveryStatus;

}
