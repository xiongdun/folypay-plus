package com.folypay.credit.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 结构化催记提交命令：文本仅作补充，业务判断依据结构化字段。 */
@Data
public class StructuredCollectionRecordBo implements Serializable {
    /** 幂等请求编号 */
    @NotBlank(message = "催记请求编号不能为空")
    private String requestId;
    private Long caseId;
    @NotNull(message = "借据ID不能为空")
    private Long loanContractId;
    private Long customerId;
    private Long scheduleId;
    private Integer overdueDays;
    @NotBlank(message = "触达方式不能为空")
    private String collectionType;
    private String collectionChannel;
    private String collector;
    @NotBlank(message = "联系人身份不能为空")
    private String contactIdentity;
    @NotBlank(message = "联系结果不能为空")
    private String contactResult;
    private String collectionResult;
    private String rejectReason;
    private LocalDate promiseDate;
    private BigDecimal promiseAmount;
    private Boolean complaintFlag;
    private Boolean lostContactFlag;
    private Boolean wrongNumberFlag;
    private Boolean partialRepaymentFlag;
    private Boolean nonSelfFlag;
    private LocalDateTime nextFollowTime;
    private String content;
    private String attachmentUrl;
    private String remark;
    private Long riskAlertId;
    private String riskActionRequestId;
}
