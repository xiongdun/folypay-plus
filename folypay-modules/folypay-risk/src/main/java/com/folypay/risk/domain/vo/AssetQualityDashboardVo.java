package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 资产质量指标看板：FPD、逾期、Ever DPD、Vintage、MOB 迁徙、催收回收率及版本归因。 */
@Data
public class AssetQualityDashboardVo implements Serializable {
    private LocalDateTime asOfTime;
    private long totalSamples;
    private long maturedSamples;
    private long immatureSamples;
    private BigDecimal collectionRecoveryRate = BigDecimal.ZERO;
    private List<AssetQualityMetricVo> metrics = new ArrayList<>();
    private List<AssetQualityVersionVo> versions = new ArrayList<>();
    private List<VintagePointVo> vintage = new ArrayList<>();
    private List<MobMigrationVo> mobMigration = new ArrayList<>();
}
