package com.folypay.credit.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 自动催收触达任务提交命令。 */
@Data
public class CollectionContactTaskBo implements Serializable {
    @NotBlank(message = "请求编号不能为空")
    private String requestNo;
    private Long caseId;
    private Long loanContractId;
    @NotNull(message = "客户ID不能为空")
    private Long customerId;
    @NotBlank(message = "触达渠道不能为空")
    private String channel;
    @NotBlank(message = "联系人号码不能为空")
    private String recipient;
    private String templateCode;
    private String content;
    private String timezone;
    private LocalDateTime scheduledTime;
}
