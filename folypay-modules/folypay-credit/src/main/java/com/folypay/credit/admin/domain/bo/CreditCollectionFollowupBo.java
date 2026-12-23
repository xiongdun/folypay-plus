package com.folypay.credit.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 催收人工登记专用命令。登记只表示人工记录，不调用真实 SMS/WhatsApp 供应商。
 */
@Data
public class CreditCollectionFollowupBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "requestId 不能为空")
    @Size(max = 128, message = "requestId 不能超过128字符")
    private String requestId;

    private Long scheduleId;

    @NotBlank(message = "催收方式不能为空")
    @Size(max = 32, message = "催收方式过长")
    private String collectionType;

    @NotBlank(message = "催收结果不能为空")
    @Size(max = 255, message = "催收结果过长")
    private String collectionResult;

    private LocalDateTime promiseDate;

    @NotBlank(message = "催收内容不能为空")
    @Size(max = 2000, message = "催收内容不能超过2000字符")
    private String content;

    @Size(max = 500, message = "附件地址过长")
    private String attachmentUrl;

    private LocalDateTime nextFollowTime;

    @Size(max = 500, message = "备注不能超过500字符")
    private String remark;
}
