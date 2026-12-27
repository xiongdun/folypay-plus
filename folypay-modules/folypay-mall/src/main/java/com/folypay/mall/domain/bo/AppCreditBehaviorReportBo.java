package com.folypay.mall.domain.bo;

import com.folypay.credit.api.domain.RemoteCreditBehaviorEventItemBo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 客户 H5 行为事件批量上报请求；客户身份、授信申请与授权记录均由服务端解析。
 *
 * @author xiongdun
 * @since 2026/12/27
 */
@Data
public class AppCreditBehaviorReportBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "批次号不能为空")
    private String batchNo;

    private String sessionId;

    private String sourcePlatform;

    private String sdkVersion;

    private String deviceId;

    private String ip;

    @Valid
    @NotEmpty(message = "行为事件列表不能为空")
    private List<RemoteCreditBehaviorEventItemBo> events = new ArrayList<>();
}
