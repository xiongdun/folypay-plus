package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskReviewAction;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 人工复审动作证据视图。
 */
@Data
@AutoMapper(target = RiskReviewAction.class)
public class RiskReviewActionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long actionId;
    private Long reviewTaskId;
    private Long decisionId;
    private Integer actionSeq;
    private Integer reviewRound;
    private String actionType;
    private Long operatorId;
    private String operatorName;
    private String operatorRole;
    private String beforeStatus;
    private String afterStatus;
    private String beforeResult;
    private String afterResult;
    private String reasonCode;
    private String opinion;
    private String supplementItems;
    private String supplementUri;
    private LocalDateTime supplementDeadline;
    private String separationCheckStatus;
    private String hardLimitCheckStatus;
    private String actionStatus;
    private LocalDateTime actionTime;
    private String errorMsg;
    private String remark;
    private Long createDept;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
