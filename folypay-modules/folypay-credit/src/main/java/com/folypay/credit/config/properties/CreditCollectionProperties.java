package com.folypay.credit.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 催收分案与触达约束配置；默认关闭，未确认的外包与合规阈值不提供默认放行。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
@Component
@ConfigurationProperties(prefix = "credit.collection")
public class CreditCollectionProperties {

    /** 催收分案总开关，默认关闭。 */
    private boolean enabled;

    /** 是否按版本化分案策略自动分派案件。 */
    private boolean assignmentEnabled;

    /** 是否启用可配置分案策略替代固定分配。 */
    private boolean configurableStrategyEnabled;

    /** 是否允许委外分案。 */
    private boolean outsourcingEnabled;

    /** 委外合规方案是否已审批确认。 */
    private boolean outsourcingApproved;

    /** 委外审批编号。 */
    private String approvalReference;

    /** 单个催收员最大在办案件数。 */
    private int maxCasesPerCollector = 200;

    /** 允许触达开始小时（0-23）。 */
    private int contactWindowStart = 8;

    /** 允许触达结束小时（1-24）。 */
    private int contactWindowEnd = 20;

    /** 默认催收触达时区。 */
    private String contactTimezone = "America/Mexico_City";

    /** 禁止触达节假日(yyyy-MM-dd)。 */
    private List<String> contactHolidays = new ArrayList<>();

    /** 同一周期内最大触达次数。 */
    private int maxContactAttemptsPerPeriod = 3;

    /** 触达次数统计周期天数。 */
    private int contactPeriodDays = 7;

    /** 是否启用本地模拟催收分案；生产环境禁止启用。 */
    private boolean mockEnabled;
}
