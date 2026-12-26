package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 欺诈确认回流命令：将确认欺诈决策关联的主体写入观察或挑战名单、特征事实与样本标签。
 */
@Data
public class FraudConfirmationBo implements Serializable {

    /** 被确认欺诈的决策ID。 */
    @NotNull(message = "决策ID不能为空")
    private Long decisionId;

    /** 确认来源(MANUAL_REVIEW/POSTLOAN/INSIDER/API)。 */
    @Size(max = 32, message = "确认来源长度不能超过32")
    private String confirmationSource;

    /** 确认原因码，默认CONFIRMED_FRAUD。 */
    @Size(max = 64, message = "原因码长度不能超过64")
    private String reasonCode;

    /** 确认说明。 */
    @Size(max = 500, message = "确认说明长度不能超过500")
    private String reason;

    /** 名单分级：OBSERVATION(默认)或CHALLENGE，禁止直接写入永久名单。 */
    @Size(max = 16, message = "名单分级长度不能超过16")
    private String listCategory;

    /** 名单失效时间；为空时按观察90天/挑战180天自动设置。 */
    private LocalDateTime expireTime;

    /** 人工补充的关联主体原值或哈希，按类型分组，例如 DEVICE/PHONE/CONTACT/BANK_ACCOUNT。 */
    private Map<String, List<String>> relatedSubjects = new LinkedHashMap<>();
}
