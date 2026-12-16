package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 风险模型主档 risk_model。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_model")
public class RiskModel extends BaseEntity {

    /** 模型ID */
    @TableId(value = "model_id")
    private Long modelId;
    /** 模型编码(唯一且不复用) */
    private String modelCode;
    /** 模型名称 */
    private String modelName;
    /** 模型用途 */
    private String modelPurpose;
    /** 适用场景 */
    private String sceneCode;
    /** 算法类型 */
    private String algorithmType;
    /** 当前冠军版本号 */
    private String currentVersion;
    /** 当前冠军版本ID */
    private Long championVersionId;
    /** 负责人用户ID */
    private Long ownerId;
    /** 模型状态 */
    private String modelStatus;
    /** 模型说明 */
    private String description;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
