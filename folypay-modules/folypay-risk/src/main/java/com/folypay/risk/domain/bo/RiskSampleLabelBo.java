package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.risk.domain.RiskSampleLabel;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/** 风险样本标签业务对象；修正始终追加新版本。 */
@Data
@AutoMapper(target = RiskSampleLabel.class, reverseConvertGenerate = false)
public class RiskSampleLabelBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 标签ID */
    @NotNull(message = "标签ID不能为空", groups = EditGroup.class)
    private Long labelId;
    /** 样本ID */
    @NotNull(message = "样本ID不能为空", groups = AddGroup.class)
    private Long sampleId;
    /** Y定义版本ID */
    @NotNull(message = "Y定义ID不能为空", groups = AddGroup.class)
    private Long yDefId;
    /** 标签类型 */
    @NotBlank(message = "标签类型不能为空", groups = AddGroup.class)
    private String labelType;
    /** 标签原始值 */
    private String labelValue;
    /** 数值标签或违约概率 */
    private BigDecimal numericValue;
    /** 标签来源事件编号 */
    private String sourceEventId;
    /** 失效原因，失效修正时必填 */
    private String invalidateReason;
    /** 标签状态，仅用于查询 */
    private String labelStatus;
    /** Y定义编码，仅用于查询 */
    private String yCode;
    /** Y定义版本，仅用于查询 */
    private String yVersion;
    /** 表现期结束时间，仅用于查询 */
    private LocalDateTime performanceEndTime;
    /** 备注 */
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
