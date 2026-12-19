package com.folypay.mall.domain.bo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 当前风险补件项的客户提交请求。 */
@Data
public class AppInstallmentSupplementSubmitBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "补件请求号不能为空")
    @Size(max = 64, message = "补件请求号过长")
    private String requestId;

    @NotBlank(message = "补件项目不能为空")
    @Size(max = 32, message = "补件项目编码过长")
    private String itemCode;

    /** 可选结构化补充字段,不得覆盖原申请快照 */
    private Map<String, Object> content = new LinkedHashMap<>();

    /** 可选受控材料列表;与content不能同时为空 */
    @Valid
    private List<AppSupplementEvidenceBo> evidenceRefs = new ArrayList<>();
}
