package com.folypay.credit.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** 支付渠道、回调与对账外部化配置；密钥只允许由环境变量注入。 */
@Data
@Component
@ConfigurationProperties(prefix = "credit.payment")
public class CreditPaymentProperties {

    /** 新交易总开关；关闭不回滚在途查单和对账。 */
    private boolean enabled;
    /** 选定适配器编码：cashier 或非生产显式 mock。 */
    private String provider;
    private String payloadKey;
    private Duration callbackTimestampWindow = Duration.ofMinutes(5);
    private String callbackVersion = "v1";
    /** 仅用于共享入口识别旧系统商户，落入旧归属后新系统绝不核销。 */
    private List<String> legacyMerchants = new ArrayList<>();
    /** 旧版本通知只记录为旧归属，不允许新系统解析执行。 */
    private List<String> legacyCallbackVersions = new ArrayList<>();
    private int recoveryBatchSize = 100;
    private int recoveryMaxAttempts = 20;
    private Duration recoverySla = Duration.ofMinutes(30);
    private Duration recoveryBackoff = Duration.ofMinutes(2);
    private List<Channel> channels = new ArrayList<>();
    private Cashier cashier = new Cashier();
    private Mock mock = new Mock();
    private Reconcile reconcile = new Reconcile();

    /** 一条经批准的业务类型/渠道/商户路由；默认不启用任何真实渠道。 */
    @Data
    public static class Channel {
        private String code;
        private String provider;
        private String merchantId;
        private String country = "MX";
        private boolean enabled;
        private List<String> paymentTypes = new ArrayList<>();
    }

    /** 通用 Cashier 协议适配配置，不指向未确认的供应商域名。 */
    @Data
    public static class Cashier {
        private String baseUrl;
        private String apiKey;
        private String apiSecret;
        private String platformCode;
        private String callbackSecret;
        private String callbackUrl;
        private String createPath;
        private String queryPath;
        private String instructionPath;
        private String settlementPath;
        private Duration connectTimeout = Duration.ofSeconds(5);
        private Duration requestTimeout = Duration.ofSeconds(20);
        private boolean enabled;
    }

    /** 双重限制的本地模拟执行器；生产 Profile 永不加载。 */
    @Data
    public static class Mock {
        private boolean enabled;
        private String result = "WAIT_PAY";
        private String channelStatus = "SIMULATED";
        private String failureCode = "SIMULATED_REJECT";
        private String payUrl = "https://sandbox.invalid/pay";
        private String referenceNo;
    }

    /** 财务/运营批准口径；未确认时必须显式选择时区，不允许静默按服务器时区。 */
    @Data
    public static class Reconcile {
        private String zoneId = "America/Mexico_City";
        private int batchSize = 100;
        private BigDecimal amountTolerance = BigDecimal.ZERO;
        private boolean approved;
        private String approvalReference;
        private boolean channelSnapshotProvided;
    }

    public ZoneId zoneId() {
        return ZoneId.of(reconcile.getZoneId());
    }
}
