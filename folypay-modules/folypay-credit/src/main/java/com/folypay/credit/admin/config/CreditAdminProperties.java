package com.folypay.credit.admin.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 信贷管理运营高风险命令配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "credit.admin")
public class CreditAdminProperties {

    /**
     * 必须双人复核的命令类型；生产可按合规要求增减。
     */
    private Set<String> dualReviewCommands = new LinkedHashSet<>(List.of(
        "GRANT_MANUAL_OVERRIDE", "LINE_ADJUST"));

    /**
     * 调用 risk/mall 摘要的同步超时提示（毫秒），Dubbo 引用同时配置超时和零重试。
     */
    private long remoteTimeoutMs = 1200;

    /**
     * 单次查询返回的最大分页大小，防止管理端无界查询。
     */
    private int maxPageSize = 100;
}
