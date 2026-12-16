package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskModel;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 风险模型主档视图对象。 */
@Data
@AutoMapper(target = RiskModel.class)
public class RiskModelVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 模型ID */ private Long modelId;
    /** 模型编码 */ private String modelCode;
    /** 模型名称 */ private String modelName;
    /** 模型用途 */ private String modelPurpose;
    /** 适用场景 */ private String sceneCode;
    /** 算法类型 */ private String algorithmType;
    /** 当前版本 */ private String currentVersion;
    /** 冠军版本ID */ private Long championVersionId;
    /** 负责人 */ private Long ownerId;
    /** 模型状态 */ private String modelStatus;
    /** 模型说明 */ private String description;
    /** 备注 */ private String remark;
    /** 创建者 */ private Long createBy;
    /** 创建时间 */ private LocalDateTime createTime;
    /** 更新者 */ private Long updateBy;
    /** 更新时间 */ private LocalDateTime updateTime;
}
