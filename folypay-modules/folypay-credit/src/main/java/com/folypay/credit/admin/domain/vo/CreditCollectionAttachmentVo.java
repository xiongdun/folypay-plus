package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 受控催收附件读取结果，入口使用 credit:collection:attachment 独立权限并写访问审计。
 */
@Data
public class CreditCollectionAttachmentVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long recordId;

    private Long loanContractId;

    private String collectionType;

    private String collectionResult;

    private String attachmentUrl;

    private String recordSource;

    private String deliveryStatus;

    private LocalDateTime collectionTime;
}
