package com.folypay.credit.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.credit.config.properties.CreditPaymentProperties;
import com.folypay.credit.domain.CreditPaymentAttempt;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.CreditPaymentReconDiff;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.mapper.CreditPaymentAttemptMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.CreditPaymentReconDiffMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 支付运营观测与脱敏告警；所有方法只读，不改变任何交易状态。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentMonitoringService {

    private final CreditPaymentOrderMapper orderMapper;
    private final CreditPaymentAttemptMapper attemptMapper;
    private final CreditPaymentReconDiffMapper diffMapper;
    private final CreditPaymentProperties properties;

    public Map<String, Object> scan() {
        LocalDateTime now = LocalDateTime.now();
        List<CreditPaymentOrder> nonterminal = orderMapper.selectList(Wrappers.<CreditPaymentOrder>lambdaQuery()
            .in(CreditPaymentOrder::getStatus, "CREATED", "WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING"));
        long unknown = nonterminal.stream().filter(item -> "UNKNOWN".equals(item.getStatus())
            || "RECOVERING".equals(item.getStatus())).count();
        long queryFailures = attemptMapper.selectCount(Wrappers.<CreditPaymentAttempt>lambdaQuery()
            .eq(CreditPaymentAttempt::getOperation, "QUERY")
            .eq(CreditPaymentAttempt::getResultStatus, "UNKNOWN"));
        long reconDiffs = diffMapper.selectCount(Wrappers.<CreditPaymentReconDiff>lambdaQuery()
            .in(CreditPaymentReconDiff::getStatus, "OPEN", "MANUAL_REQUIRED", "APPROVED"));
        Duration sla = properties.getRecoverySla() == null ? Duration.ofMinutes(30) : properties.getRecoverySla();
        LocalDateTime threshold = now.minus(sla);
        long slaBreached = nonterminal.stream().filter(item -> ageAnchor(item).isBefore(threshold)).count();
        long oldestSeconds = nonterminal.stream().mapToLong(item ->
            Math.max(0L, Duration.between(ageAnchor(item), now).toSeconds())).max().orElse(0L);
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("backlog", nonterminal.size());
        report.put("unknown", unknown);
        report.put("queryFailures", queryFailures);
        report.put("reconDifferences", reconDiffs);
        report.put("slaBreached", slaBreached);
        report.put("oldestRecoverySeconds", oldestSeconds);
        if (slaBreached > 0) {
            log.warn("支付恢复SLA告警 backlog={} unknown={} queryFailures={} reconDifferences={} slaBreached={} oldestSeconds={}",
                nonterminal.size(), unknown, queryFailures, reconDiffs, slaBreached, oldestSeconds);
            for (CreditPaymentOrder order : nonterminal) {
                if (ageAnchor(order).isBefore(threshold)) {
                    log.warn("支付人工SLA队列 paymentOrderId={} paymentType={} status={} postingStatus={} ageSeconds={}",
                        order.getPaymentOrderId(), order.getPaymentType(), order.getStatus(),
                        order.getLocalPostingStatus(),
                        Math.max(0L, Duration.between(ageAnchor(order), now).toSeconds()));
                }
            }
        }
        if (reconDiffs > 0) {
            log.warn("支付对账差异待核对 count={} statuses=OPEN,MANUAL_REQUIRED,APPROVED", reconDiffs);
        }
        return report;
    }

    /** 超过SLA的处理中/未知/本地联动失败交易进入人工处理入口，不自动重发资金请求。 */
    public List<CreditPaymentOrderVo> manualQueue() {
        Duration sla = properties.getRecoverySla() == null ? Duration.ofMinutes(30) : properties.getRecoverySla();
        LocalDateTime threshold = LocalDateTime.now().minus(sla);
        return orderMapper.selectList(Wrappers.<CreditPaymentOrder>lambdaQuery()
                .and(wrapper -> wrapper
                    .in(CreditPaymentOrder::getStatus, "CREATED", "WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING")
                    .or().in(CreditPaymentOrder::getLocalPostingStatus, "PENDING", "PROCESSING", "FAILED"))
                .orderByDesc(CreditPaymentOrder::getPaymentOrderId))
            .stream().filter(order -> ageAnchor(order).isBefore(threshold)
                || order.getRecoveryCount() != null
                && order.getRecoveryCount() >= properties.getRecoveryMaxAttempts())
            .map(this::toVo).toList();
    }

    private LocalDateTime ageAnchor(CreditPaymentOrder order) {
        if (order.getAcceptedTime() != null) {
            return order.getAcceptedTime();
        }
        return order.getCreateTime() == null ? LocalDateTime.now() : order.getCreateTime();
    }

    private CreditPaymentOrderVo toVo(CreditPaymentOrder source) {
        CreditPaymentOrderVo target = new CreditPaymentOrderVo();
        BeanUtils.copyProperties(source, target);
        return target;
    }
}
