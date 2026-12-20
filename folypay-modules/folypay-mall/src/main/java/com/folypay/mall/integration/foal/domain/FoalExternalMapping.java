package com.folypay.mall.integration.foal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** FOAL 外部主数据/订单与内部标识映射。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_foal_external_mapping")
public class FoalExternalMapping extends BaseEntity {
    @TableId(value = "mapping_id", type = IdType.ASSIGN_ID)
    private Long mappingId;
    private String mappingType;
    private String externalId;
    private String internalId;
    private String ownerSystem;
    @EncryptField
    private String payloadData;
    private String payloadHash;
    private String externalUpdatedTime;
    private String syncVersion;
    private LocalDateTime lastEventTime;
}
