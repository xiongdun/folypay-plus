package com.folypay.risk.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 反欺诈能力配置；设备指纹、行为事件、关系网络与欺诈剧本默认关闭。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
@Component
@ConfigurationProperties(prefix = "risk.fraud")
public class RiskFraudProperties {

    /** 反欺诈总开关，默认关闭。 */
    private boolean enabled;

    /** 设备指纹识别开关。 */
    private boolean deviceFingerprintEnabled;

    /** 行为事件特征开关。 */
    private boolean behaviorEventEnabled;

    /** 关系网络变量开关。 */
    private boolean relationGraphEnabled;

    /** 欺诈剧本策略开关。 */
    private boolean scriptStrategyEnabled;

    /** 设备风险证据保留天数。 */
    private long deviceRetentionDays = 180;

    /** 关系网络最大遍历跳数。 */
    private int relationMaxDepth = 2;

    /** 关系网络单次最大节点数。 */
    private int relationMaxNodes = 50;

    /** 反欺诈依赖异常时的降级路径：FAIL/MANUAL/WAITING_DATA。 */
    private String degradePath = "MANUAL";

    /** 是否启用本地模拟反欺诈数据；生产环境禁止启用。 */
    private boolean mockEnabled;

    /** 内部勾结监测统计窗口天数。 */
    private int insiderWindowDays = 90;

    /** 内部勾结偏离判断的最小经手样本数。 */
    private int insiderMinSamples = 5;

    /** 员工或门店通过率显著高于同岗均值的偏离阈值。 */
    private BigDecimal insiderPassRateDeviationThreshold = new BigDecimal("0.20");

    /** 员工或门店坏账率显著高于同岗均值的偏离阈值。 */
    private BigDecimal insiderBadRateDeviationThreshold = new BigDecimal("0.10");

    /** 非工作时间开始小时(含)，默认22点。 */
    private int insiderOffHoursStartHour = 22;

    /** 非工作时间结束小时(不含)，默认6点。 */
    private int insiderOffHoursEndHour = 6;

    /** 近7天非工作时间操作集中阈值。 */
    private int insiderOffHoursMinCount = 3;

    /** 同一员工或门店客户/批次集中度阈值。 */
    private BigDecimal insiderConcentrationThreshold = new BigDecimal("0.50");

    /** 关键字段反复修改次数阈值。 */
    private int insiderKeyFieldEditThreshold = 3;
}
