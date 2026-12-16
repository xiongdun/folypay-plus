package com.folypay.credit.api.domain.apply;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 行为数据上传请求(通讯录/已装应用/位置轨迹/通话记录, 独立于进件报文)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class RemoteBehaviorUpload implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 授信申请编号
     */
    @NotBlank(message = "授信申请编号不能为空")
    private String applyNo;

    /**
     * 数据类型(CONTACT_BOOK INSTALLED_APPS LOCATION_HISTORY CALL_LOG)
     */
    @NotBlank(message = "行为数据类型不能为空")
    private String behaviorType;

    /**
     * 授权记录ID
     */
    @NotNull(message = "授权记录ID不能为空")
    private Long consentId;

    /**
     * 文件名
     */
    private String fileName;

    /**
     * 原始文件内容(JSON数组)
     */
    @NotNull(message = "行为数据文件不能为空")
    private byte[] data;

    /**
     * 来源
     */
    private String source;

}
