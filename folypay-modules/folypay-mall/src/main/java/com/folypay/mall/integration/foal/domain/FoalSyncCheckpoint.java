package com.folypay.mall.integration.foal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** FOAL 增量同步检查点；一致版本与断点页分开保存。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_foal_sync_checkpoint")
public class FoalSyncCheckpoint extends BaseEntity {
    @TableId(value = "checkpoint_id", type = IdType.ASSIGN_ID)
    private Long checkpointId;
    private String syncType;
    private String syncVersion;
    private String consistentVersion;
    private Integer nextPage;
    private String status;
    private LocalDateTime windowStart;
    private LocalDateTime windowEnd;
    private LocalDateTime checkpointTime;
    private LocalDateTime lastSuccessTime;
    private Long itemCount;
    private String lastError;
}
