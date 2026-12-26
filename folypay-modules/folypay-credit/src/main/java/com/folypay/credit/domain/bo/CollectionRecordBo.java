package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CollectionRecord;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 催收记录业务对象 collection_record
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = CollectionRecord.class, reverseConvertGenerate = false)
public class CollectionRecordBo implements Serializable {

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

    /** risk 预警关联ID */
    private Long riskAlertId;

    /** risk 处置请求编号 */
    private String riskActionRequestId;

    /** 关联催收案件ID */
    private Long caseId;

    /** 结构化催收结果 */
    private String structuredResult;

    /** 结构化结果报文(JSON) */
    private String structuredPayload;

    /** 承诺还款金额 */
    private BigDecimal promiseAmount;

    /** 触达渠道 */
    private String contactChannel;

    /** 外部请求或触达回执号 */
    private String receiptNo;

    /**
     * 备注
     */
    private String remark;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
