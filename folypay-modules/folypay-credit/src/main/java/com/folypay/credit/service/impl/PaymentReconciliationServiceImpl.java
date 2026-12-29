package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.config.properties.CreditPaymentProperties;
import com.folypay.credit.core.payment.PaymentChannelGateway;
import com.folypay.credit.core.payment.PaymentChannelResponse;
import com.folypay.credit.core.payment.PaymentPrivacy;
import com.folypay.credit.core.payment.PaymentSettlementRecord;
import com.folypay.credit.core.payment.PaymentSettlementRequest;
import com.folypay.credit.core.payment.PaymentSettlementResponse;
import com.folypay.credit.core.payment.PaymentStateMachine;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.CreditPaymentReconAction;
import com.folypay.credit.domain.CreditPaymentReconBatch;
import com.folypay.credit.domain.CreditPaymentReconDiff;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.domain.vo.CreditPaymentReconActionVo;
import com.folypay.credit.domain.vo.CreditPaymentReconBatchVo;
import com.folypay.credit.domain.vo.CreditPaymentReconDiffVo;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.CreditPaymentReconActionMapper;
import com.folypay.credit.mapper.CreditPaymentReconBatchMapper;
import com.folypay.credit.mapper.CreditPaymentReconDiffMapper;
import com.folypay.credit.service.IPaymentApplicationService;
import com.folypay.credit.service.IPaymentReconciliationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** 每日对账与差异处理；自动恢复只复用统一支付应用服务，不直接改账务表。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentReconciliationServiceImpl implements IPaymentReconciliationService {

    private final CreditPaymentReconBatchMapper batchMapper;
    private final CreditPaymentReconDiffMapper diffMapper;
    private final CreditPaymentReconActionMapper actionMapper;
    private final CreditPaymentOrderMapper orderMapper;
    private final List<PaymentChannelGateway> gateways;
    private final CreditPaymentProperties properties;
    private final IPaymentApplicationService paymentApplicationService;
    private final JsonMapper jsonMapper;

    @Override
    public CreditPaymentReconBatchVo reconcile(String channel, String merchantId, LocalDate businessDate,
                                               String timezone, String paymentType) {
        String channelCode = upper(channel);
        String type = upper(paymentType);
        String zoneId = StringUtils.blankToDefault(timezone, properties.getReconcile().getZoneId());
        if (StringUtils.isBlank(channelCode) || StringUtils.isBlank(merchantId)
            || businessDate == null || !Set.of("DOWN_PAYMENT", "DISBURSEMENT", "REPAYMENT").contains(type)) {
            throw new ServiceException("对账范围参数不完整");
        }
        ZoneId businessZone;
        try {
            businessZone = ZoneId.of(zoneId);
        } catch (RuntimeException exception) {
            throw new ServiceException("对账业务时区不合法");
        }
        CreditPaymentProperties.Channel route = properties.getChannels().stream()
            .filter(CreditPaymentProperties.Channel::isEnabled)
            .filter(item -> channelCode.equals(upper(item.getCode())) && merchantId.equals(item.getMerchantId()))
            .filter(item -> item.getPaymentTypes().stream().map(PaymentReconciliationServiceImpl::upper).anyMatch(type::equals))
            .findFirst().orElseThrow(() -> new ServiceException("对账范围没有已启用渠道商户路由"));
        PaymentChannelGateway gateway = gateways.stream()
            .filter(item -> upper(item.providerCode()).equals(upper(route.getProvider())))
            .findFirst().orElseThrow(() -> new ServiceException("对账渠道适配器未启用"));
        CreditPaymentReconBatch existing = batchMapper.selectOne(Wrappers.<CreditPaymentReconBatch>lambdaQuery()
            .eq(CreditPaymentReconBatch::getChannel, channelCode)
            .eq(CreditPaymentReconBatch::getMerchantId, merchantId)
            .eq(CreditPaymentReconBatch::getBusinessDate, businessDate)
            .eq(CreditPaymentReconBatch::getTimezone, zoneId)
            .eq(CreditPaymentReconBatch::getPaymentType, type));
        if (existing != null && !"FAILED".equals(existing.getStatus())) {
            return toBatchVo(existing);
        }
        LocalDateTime now = LocalDateTime.now();
        CreditPaymentReconBatch batch = existing;
        if (batch == null) {
            batch = new CreditPaymentReconBatch();
            batch.setBatchId(IdWorker.getId());
            batch.setBatchNo("REC" + businessDate + "-" + type + "-" + batchIdSuffix());
            batch.setChannel(channelCode);
            batch.setProvider(upper(route.getProvider()));
            batch.setMerchantId(merchantId);
            batch.setBusinessDate(businessDate);
            batch.setTimezone(zoneId);
            batch.setPaymentType(type);
            batch.setLocalCount(0);
            batch.setChannelCount(0);
            batch.setMatchedCount(0);
            batch.setDiffCount(0);
            batch.setUnresolvedCount(0);
            batch.setVersion(0);
            batch.setCreateTime(now);
        } else {
            diffMapper.delete(Wrappers.<CreditPaymentReconDiff>lambdaQuery()
                .eq(CreditPaymentReconDiff::getBatchId, batch.getBatchId()));
            batch.setVersion(batch.getVersion() == null ? 0 : batch.getVersion());
        }
        batch.setStatus("RUNNING");
        batch.setStartedTime(now);
        batch.setCompletedTime(null);
        batch.setErrorMessage(null);
        batch.setUpdateTime(now);
        if (existing == null) {
            batchMapper.insert(batch);
        } else {
            batchMapper.updateById(batch);
        }

        PaymentSettlementResponse snapshot;
        try {
            PaymentSettlementRequest request = new PaymentSettlementRequest();
            request.setProvider(upper(route.getProvider()));
            request.setChannel(channelCode);
            request.setMerchantId(merchantId);
            request.setPaymentType(type);
            request.setBusinessDate(businessDate);
            request.setTimezone(zoneId);
            snapshot = gateway.settlement(request);
            if (snapshot == null || StringUtils.isBlank(snapshot.getSnapshotVersion()) || snapshot.getRecords() == null) {
                throw new ServiceException("渠道对账快照缺少版本或记录");
            }
        } catch (RuntimeException exception) {
            batch.setStatus("FAILED");
            batch.setErrorMessage(PaymentPrivacy.safe(exception.getMessage(), 500));
            batch.setUpdateTime(LocalDateTime.now());
            batchMapper.updateById(batch);
            return toBatchVo(batch);
        }
        batch.setChannelVersion(snapshot.getSnapshotVersion());
        batch.setChannelFileRef(PaymentPrivacy.safe(snapshot.getFileRef(), 500));
        List<CreditPaymentOrder> localOrders = localOrders(batch, businessZone);
        batch.setLocalCount(localOrders.size());
        batch.setChannelCount(snapshot.getRecords().size());
        batch.setLocalSnapshotHash(EncryptUtils.encryptBySha256(localSnapshot(localOrders)));
        batch.setChannelSnapshotHash(EncryptUtils.encryptBySha256(channelSnapshot(snapshot)));

        Map<String, List<Integer>> byTrade = new HashMap<>();
        Map<String, List<Integer>> byMerchantOrder = new HashMap<>();
        Map<String, List<Integer>> byRequest = new HashMap<>();
        for (int index = 0; index < snapshot.getRecords().size(); index++) {
            PaymentSettlementRecord record = snapshot.getRecords().get(index);
            addIndex(byTrade, record.getChannelTradeNo(), index);
            addIndex(byMerchantOrder, record.getMerchantOrderNo(), index);
            addIndex(byRequest, record.getBusinessRequestNo(), index);
        }
        Set<Integer> consumed = new HashSet<>();
        List<AutoCandidate> autoCandidates = new ArrayList<>();
        int matched = 0;
        for (CreditPaymentOrder order : localOrders) {
            List<Integer> candidates = candidates(order, byTrade, byMerchantOrder, byRequest);
            if (candidates.isEmpty()) {
                saveDiff(batch, order, null, "CHANNEL_MISSING", "MANUAL_REQUIRED", "NEW",
                    "渠道快照缺少本交易记录", null);
                continue;
            }
            if (candidates.size() > 1) {
                consumed.addAll(candidates);
                PaymentSettlementRecord record = snapshot.getRecords().get(candidates.getFirst());
                saveDiff(batch, order, record, "DUPLICATE_CHANNEL_TRADE", "MANUAL_REQUIRED", "NEW",
                    "同一支付交易匹配到多条渠道记录", null);
                continue;
            }
            int recordIndex = candidates.getFirst();
            consumed.add(recordIndex);
            PaymentSettlementRecord record = snapshot.getRecords().get(recordIndex);
            if (!scopeMatches(order, record)) {
                saveDiff(batch, order, record, "OWNERSHIP_ANOMALY", "MANUAL_REQUIRED", "UNKNOWN",
                    "渠道记录商户或渠道归属不匹配", null);
                continue;
            }
            if (StringUtils.isBlank(record.getStatus()) || StringUtils.isBlank(record.getCurrency())
                || effectiveChannelAmount(record) == null || StringUtils.isBlank(record.getChannelTradeNo())) {
                saveDiff(batch, order, record, "UNCLASSIFIED", "MANUAL_REQUIRED", "NEW",
                    "渠道记录缺少状态、金额、币种或流水号，不能自动分类", null);
                continue;
            }
            if (!order.getCurrency().equals(upper(record.getCurrency()))) {
                saveDiff(batch, order, record, "CURRENCY_MISMATCH", "MANUAL_REQUIRED", "NEW",
                    "渠道币种与本地交易币种不一致", null);
                continue;
            }
            if (!amountMatches(batch.getPaymentType(), order.getAmount(), record)) {
                saveDiff(batch, order, record, "AMOUNT_MISMATCH", "MANUAL_REQUIRED", "NEW",
                    "渠道金额与本地交易金额不一致", null);
                continue;
            }
            String channelStatus = PaymentStateMachine.normalizeProviderStatus(record.getStatus());
            boolean localPostingPending = "SUCCESS".equals(order.getStatus())
                && !"POSTED".equals(order.getLocalPostingStatus());
            if (channelStatus.equals(order.getStatus()) && !localPostingPending) {
                matched++;
                continue;
            }
            boolean autoEligible = "SUCCESS".equals(channelStatus)
                && ("SUCCESS".equals(order.getStatus()) && localPostingPending
                || Set.of("CREATED", "WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING")
                .contains(order.getStatus()));
            CreditPaymentReconDiff diff = saveDiff(batch, order, record, "STATUS_MISMATCH",
                autoEligible ? "OPEN" : "MANUAL_REQUIRED", "NEW",
                autoEligible ? "渠道成功且归属金额币种一致，等待同一交易自动恢复"
                    : "渠道状态与本地状态不一致，需人工核对", null);
            if (autoEligible) {
                autoCandidates.add(new AutoCandidate(diff.getDiffId(), order.getPaymentOrderId()));
            }
        }
        for (int index = 0; index < snapshot.getRecords().size(); index++) {
            if (consumed.contains(index)) {
                continue;
            }
            PaymentSettlementRecord record = snapshot.getRecords().get(index);
            String ownership = record.getMerchantId() == null || record.getChannel() == null
                || merchantId.equals(record.getMerchantId()) && channelCode.equals(upper(record.getChannel()))
                ? "UNKNOWN" : "UNKNOWN";
            String typeCode = StringUtils.isBlank(record.getChannelTradeNo()) || effectiveChannelAmount(record) == null
                || StringUtils.isBlank(record.getStatus()) ? "UNCLASSIFIED" : "LOCAL_MISSING";
            saveDiff(batch, null, record, typeCode, "MANUAL_REQUIRED", ownership,
                "渠道存在记录但本地无对应支付交易，不自动入账", null);
        }
        batch.setMatchedCount(matched);
        for (AutoCandidate candidate : autoCandidates) {
            autoRecover(batch, candidate.diffId);
        }
        List<CreditPaymentReconDiff> diffs = diffMapper.selectList(Wrappers.<CreditPaymentReconDiff>lambdaQuery()
            .eq(CreditPaymentReconDiff::getBatchId, batch.getBatchId()));
        long unresolved = diffs.stream().filter(diff -> !"AUTO_RECOVERED".equals(diff.getStatus())
            && !"RESOLVED".equals(diff.getStatus())).count();
        batch.setDiffCount(diffs.size());
        batch.setUnresolvedCount(Math.toIntExact(unresolved));
        batch.setStatus(unresolved == 0 ? "COMPLETED" : "READY_FOR_REVIEW");
        batch.setCompletedTime(unresolved == 0 ? LocalDateTime.now() : null);
        batch.setUpdateTime(LocalDateTime.now());
        batchMapper.updateById(batch);
        return toBatchVo(batchMapper.selectById(batch.getBatchId()));
    }

    @Override
    public int reconcileDaily(LocalDate businessDate) {
        LocalDate date = businessDate == null ? LocalDate.now(properties.zoneId()) : businessDate;
        int processed = 0;
        Set<String> scopes = new HashSet<>();
        for (CreditPaymentProperties.Channel route : properties.getChannels()) {
            if (!route.isEnabled() || !"MX".equalsIgnoreCase(route.getCountry())) {
                continue;
            }
            for (String type : route.getPaymentTypes()) {
                String scope = upper(route.getCode()) + "|" + route.getMerchantId() + "|" + upper(type);
                if (!scopes.add(scope)) {
                    continue;
                }
                try {
                    CreditPaymentReconBatchVo result = reconcile(route.getCode(), route.getMerchantId(), date,
                        properties.getReconcile().getZoneId(), type);
                    if (!"FAILED".equals(result.getStatus())) {
                        processed++;
                    }
                } catch (RuntimeException exception) {
                    log.warn("对账范围处理失败 channel={} type={} code={}", upper(route.getCode()),
                        upper(type), PaymentPrivacy.errorCode(exception));
                }
            }
        }
        return processed;
    }

    @Override
    public int recoverApprovedDiffs(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        List<CreditPaymentReconDiff> approved = diffMapper.selectList(Wrappers.<CreditPaymentReconDiff>lambdaQuery()
            .eq(CreditPaymentReconDiff::getStatus, "APPROVED")
            .isNotNull(CreditPaymentReconDiff::getApprovedBy)
            .orderByAsc(CreditPaymentReconDiff::getDiffId)
            .last("limit " + limit));
        int completed = 0;
        for (CreditPaymentReconDiff diff : approved) {
            if (executeApproved(diff, "RECOVERY-JOB")) {
                completed++;
            }
        }
        return completed;
    }

    @Override
    public PageResult<CreditPaymentReconBatchVo> queryBatches(String status, PageQuery pageQuery) {
        var page = batchMapper.selectVoPage(pageQuery.build(), QueryBuilder.lambda(CreditPaymentReconBatch.class)
            .eqIfText(CreditPaymentReconBatch::getStatus, status)
            .orderByDesc(CreditPaymentReconBatch::getBatchId).build());
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public List<CreditPaymentReconDiffVo> listDiffs(Long batchId, String status) {
        return diffMapper.selectVoList(QueryBuilder.lambda(CreditPaymentReconDiff.class)
            .eqIfPresent(CreditPaymentReconDiff::getBatchId, batchId)
            .eqIfText(CreditPaymentReconDiff::getStatus, status)
            .orderByDesc(CreditPaymentReconDiff::getDiffId).build());
    }

    @Override
    public List<CreditPaymentReconActionVo> listActions(Long diffId) {
        requireDiff(diffId);
        return actionMapper.selectVoList(QueryBuilder.lambda(CreditPaymentReconAction.class)
            .eq(CreditPaymentReconAction::getDiffId, diffId)
            .orderByAsc(CreditPaymentReconAction::getActionId).build());
    }

    @Override
    public CreditPaymentReconDiffVo requestRecovery(Long diffId, String requestId, String operator) {
        validateCommand(requestId, operator, "恢复申请");
        CreditPaymentReconDiff existingAction = findAction(requestId, diffId, "REQUEST_RECOVERY", operator);
        if (existingAction != null) {
            return toDiffVo(requireDiff(diffId));
        }
        CreditPaymentReconDiff diff = requireDiff(diffId);
        if (StringUtils.isNotBlank(diff.getRequestedBy())) {
            throw new ServiceException("该差异已有待复核的恢复申请");
        }
        if (!Set.of("MANUAL_REQUIRED", "OPEN", "REJECTED").contains(diff.getStatus())) {
            throw new ServiceException("当前差异状态不允许申请恢复");
        }
        if (!manualRecoverable(diff)) {
            throw new ServiceException("仅渠道成功、归属金额币种一致的未入账差异可申请按原交易恢复");
        }
        diff.setRequestedBy(operator);
        diff.setRequestedTime(LocalDateTime.now());
        diff.setRecoveryRequestId(requestId);
        diff.setStatus("MANUAL_REQUIRED");
        diff.setResolution("已提交恢复申请，等待不同授权人员复核批准");
        if (diffMapper.updateById(diff) == 0) {
            throw new ServiceException("差异状态并发更新");
        }
        audit(diffId, "REQUEST_RECOVERY", operator, "RECONCILIATION_OPERATOR", requestId, "PENDING", "申请按原支付交易恢复");
        return toDiffVo(diff);
    }

    @Override
    public CreditPaymentReconDiffVo reviewRecovery(Long diffId, String approvalRequestId, String approver,
                                                   boolean approve, String note) {
        validateCommand(approvalRequestId, approver, "恢复复核");
        CreditPaymentReconDiff diff = requireDiff(diffId);
        CreditPaymentReconAction duplicate = findActionRaw(approvalRequestId);
        if (duplicate != null) {
            if (!Objects.equals(duplicate.getDiffId(), diffId)
                || !approve && !"REJECT".equals(duplicate.getActionType())
                || approve && !"APPROVE".equals(duplicate.getActionType())
                || !Objects.equals(duplicate.getOperatorId(), approver)) {
                throw new ServiceException("复核命令号已被其他操作占用");
            }
            return toDiffVo(diff);
        }
        if (StringUtils.isBlank(diff.getRequestedBy()) || StringUtils.isBlank(diff.getRecoveryRequestId())) {
            throw new ServiceException("不存在待复核的恢复申请");
        }
        if (diff.getRequestedBy().equals(approver)) {
            throw new ServiceException("恢复申请人与复核批准人必须为不同人员");
        }
        if (!Set.of("MANUAL_REQUIRED", "APPROVED").contains(diff.getStatus())) {
            throw new ServiceException("当前差异状态不允许复核");
        }
        if (!manualRecoverable(diff)) {
            throw new ServiceException("当前证据不满足受控恢复条件，金额/币种不一致不得自动放行");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!approve) {
            diff.setStatus("REJECTED");
            diff.setApprovedBy(approver);
            diff.setApprovedTime(now);
            diff.setResolution("复核拒绝:" + PaymentPrivacy.safe(StringUtils.blankToDefault(note, "无补充说明"), 500));
            if (diffMapper.updateById(diff) == 0) {
                throw new ServiceException("差异状态并发更新");
            }
            audit(diffId, "REJECT", approver, "RECONCILIATION_APPROVER", approvalRequestId, "SUCCESS",
                PaymentPrivacy.safe(note, 900));
            return toDiffVo(diff);
        }
        if ("APPROVED".equals(diff.getStatus()) && diff.getApprovedBy() != null
            && !approver.equals(diff.getApprovedBy())) {
            throw new ServiceException("该差异已由其他人员批准");
        }
        if (!"APPROVED".equals(diff.getStatus())) {
            diff.setStatus("APPROVED");
            diff.setApprovedBy(approver);
            diff.setApprovedTime(now);
            diff.setResolution("已获双人复核批准，等待按原交易恢复");
            if (diffMapper.updateById(diff) == 0) {
                throw new ServiceException("差异状态并发更新");
            }
            audit(diffId, "APPROVE", approver, "RECONCILIATION_APPROVER", approvalRequestId, "SUCCESS",
                PaymentPrivacy.safe(note, 900));
        }
        executeApproved(diff, approvalRequestId + ":EXEC");
        return toDiffVo(requireDiff(diffId));
    }

    @Override
    public CreditPaymentReconDiffVo resolveManually(Long diffId, String requestId, String operator, String conclusion) {
        validateCommand(requestId, operator, "人工核对");
        if (StringUtils.isBlank(conclusion) || conclusion.length() > 800) {
            throw new ServiceException("人工核对结论不能为空且不得超过800字");
        }
        CreditPaymentReconAction duplicate = findActionRaw(requestId);
        if (duplicate != null) {
            if (!Objects.equals(duplicate.getDiffId(), diffId)
                || !"COMPARE".equals(duplicate.getActionType())
                || !Objects.equals(duplicate.getOperatorId(), operator)) {
                throw new ServiceException("核对命令号已被其他操作占用");
            }
            return toDiffVo(requireDiff(diffId));
        }
        CreditPaymentReconDiff diff = requireDiff(diffId);
        if (!Set.of("MANUAL_REQUIRED", "OPEN", "REJECTED").contains(diff.getStatus())) {
            throw new ServiceException("当前差异状态不允许人工关闭核对");
        }
        diff.setStatus("RESOLVED");
        diff.setApprovedBy(operator);
        diff.setResolvedTime(LocalDateTime.now());
        diff.setResolution("人工核对结论:" + PaymentPrivacy.safe(conclusion, 800));
        if (diffMapper.updateById(diff) == 0) {
            throw new ServiceException("差异状态并发更新");
        }
        audit(diffId, "COMPARE", operator, "RECONCILIATION_OPERATOR", requestId, "SUCCESS",
            PaymentPrivacy.safe(conclusion, 900));
        return toDiffVo(diff);
    }

    private void autoRecover(CreditPaymentReconBatch batch, Long diffId) {
        CreditPaymentReconDiff diff = diffMapper.selectById(diffId);
        if (diff == null) {
            return;
        }
        diff.setStatus("AUTO_RECOVERING");
        diff.setResolution("证据完整，正在按原支付交易恢复本地状态");
        diff.setUpdateTime(LocalDateTime.now());
        diffMapper.updateById(diff);
        try {
            CreditPaymentOrder order = orderMapper.selectById(diff.getPaymentOrderId());
            if (order == null) {
                throw new ServiceException("本地支付交易不存在");
            }
            if ("SUCCESS".equals(order.getStatus())) {
                paymentApplicationService.retryLocalPosting(order.getPaymentOrderId());
            } else {
                PaymentChannelResponse response = new PaymentChannelResponse();
                response.setStatus("SUCCESS");
                response.setChannelStatus("CHANNEL_SUCCESS");
                response.setChannelTradeNo(StringUtils.blankToDefault(diff.getChannelTradeNo(), order.getChannelTradeNo()));
                response.setReceivedAmount(diff.getChannelAmount());
                response.setCurrency(diff.getChannelCurrency());
                response.setFinalTime(LocalDateTime.now());
                String digest = EncryptUtils.encryptBySha256(batch.getBatchId() + "|" + diffId + "|"
                    + response.getChannelTradeNo() + "|" + diff.getChannelAmount() + "|" + diff.getChannelCurrency());
                paymentApplicationService.recordExternalResult(order.getPaymentOrderId(), "RECONCILE",
                    "RECON:" + batch.getBatchId() + ":" + diffId, digest, response, 0L);
            }
            CreditPaymentOrderVo refreshed = paymentApplicationService.getById(order.getPaymentOrderId());
            if ("SUCCESS".equals(refreshed.getStatus()) && "POSTED".equals(refreshed.getLocalPostingStatus())) {
                diff.setStatus("AUTO_RECOVERED");
                diff.setResolvedTime(LocalDateTime.now());
                diff.setResolution("归属金额币种一致，按同一支付交易自动恢复成功");
                diff.setApprovedBy("AUTO");
            } else {
                diff.setStatus("MANUAL_REQUIRED");
                diff.setResolution("自动恢复未完成:" + PaymentPrivacy.safe(refreshed.getPostingError(), 400));
            }
        } catch (RuntimeException exception) {
            diff.setStatus("MANUAL_REQUIRED");
            diff.setResolution("自动恢复失败，转人工:" + PaymentPrivacy.errorMessage(exception));
        }
        diff.setUpdateTime(LocalDateTime.now());
        diffMapper.updateById(diff);
    }

    private boolean executeApproved(CreditPaymentReconDiff diff, String auditRequestId) {
        try {
            CreditPaymentOrder order = orderMapper.selectById(diff.getPaymentOrderId());
            if (order == null) {
                throw new ServiceException("本地支付交易不存在");
            }
            if ("SUCCESS".equals(order.getStatus())) {
                paymentApplicationService.retryLocalPosting(order.getPaymentOrderId());
            } else {
                paymentApplicationService.recover(order.getPaymentOrderId());
            }
            CreditPaymentOrderVo refreshed = paymentApplicationService.getById(order.getPaymentOrderId());
            boolean resolved = "SUCCESS".equals(refreshed.getStatus())
                && "POSTED".equals(refreshed.getLocalPostingStatus());
            diff.setStatus(resolved ? "RESOLVED" : "APPROVED");
            diff.setResolvedTime(resolved ? LocalDateTime.now() : null);
            diff.setResolution(resolved ? "双人复核批准后按原支付交易恢复成功"
                : "批准恢复已执行，等待渠道/本地最终确认:" + PaymentPrivacy.safe(refreshed.getPostingError(), 300));
            diff.setUpdateTime(LocalDateTime.now());
            diffMapper.updateById(diff);
            audit(diff.getDiffId(), "EXECUTE", diff.getApprovedBy(), "RECONCILIATION_APPROVER",
                truncate(auditRequestId, 128), resolved ? "SUCCESS" : "PENDING", "复用统一支付应用服务恢复同一交易");
            return resolved;
        } catch (RuntimeException exception) {
            diff.setStatus("APPROVED");
            diff.setResolution("批准恢复暂不可用，等待重试:" + PaymentPrivacy.errorMessage(exception));
            diff.setUpdateTime(LocalDateTime.now());
            diffMapper.updateById(diff);
            audit(diff.getDiffId(), "EXECUTE", diff.getApprovedBy(), "RECONCILIATION_APPROVER",
                truncate(auditRequestId, 128), "RETRY",
                PaymentPrivacy.safe(exception.getMessage(), 900));
            return false;
        }
    }

    private List<CreditPaymentOrder> localOrders(CreditPaymentReconBatch batch, ZoneId businessZone) {
        List<CreditPaymentOrder> candidates = orderMapper.selectList(Wrappers.<CreditPaymentOrder>lambdaQuery()
            .eq(CreditPaymentOrder::getChannel, batch.getChannel())
            .eq(CreditPaymentOrder::getMerchantId, batch.getMerchantId())
            .eq(CreditPaymentOrder::getPaymentType, batch.getPaymentType())
            .orderByAsc(CreditPaymentOrder::getPaymentOrderId));
        ZoneId persistedZone = ZoneId.systemDefault();
        return candidates.stream().filter(order -> {
            LocalDateTime anchor = order.getFinalTime() != null ? order.getFinalTime()
                : order.getAcceptedTime() != null ? order.getAcceptedTime()
                : order.getCreateTime() != null ? order.getCreateTime() : order.getUpdateTime();
            return anchor != null && anchor.atZone(persistedZone).withZoneSameInstant(businessZone).toLocalDate()
                .equals(batch.getBusinessDate());
        }).toList();
    }

    private CreditPaymentReconDiff saveDiff(CreditPaymentReconBatch batch, CreditPaymentOrder order,
                                             PaymentSettlementRecord record, String type, String status,
                                             String ownership, String reason, LocalDateTime finalTime) {
        CreditPaymentReconDiff diff = new CreditPaymentReconDiff();
        diff.setDiffId(IdWorker.getId());
        diff.setBatchId(batch.getBatchId());
        diff.setPaymentOrderId(order == null ? null : order.getPaymentOrderId());
        diff.setChannelTradeNo(record == null ? order == null ? null : order.getChannelTradeNo()
            : truncate(record.getChannelTradeNo(), 128));
        diff.setChannelBusinessRequestNo(record == null ? order == null ? null : order.getPaymentNo()
            : firstNonBlank(record.getMerchantOrderNo(), record.getBusinessRequestNo()));
        diff.setDiffType(type);
        diff.setChannelStatus(record == null ? null : truncate(record.getStatus(), 64));
        diff.setLocalStatus(order == null ? null : order.getStatus());
        diff.setLocalAmount(order == null ? null : order.getAmount());
        diff.setChannelAmount(record == null ? null : effectiveChannelAmount(record));
        diff.setLocalCurrency(order == null ? null : order.getCurrency());
        diff.setChannelCurrency(record == null ? null : upper(record.getCurrency()));
        diff.setLocalMerchantId(order == null ? null : order.getMerchantId());
        diff.setChannelMerchantId(record == null ? null : record.getMerchantId());
        diff.setOwnership(ownership);
        diff.setEvidenceJson(evidenceJson(order, record, reason));
        diff.setStatus(status);
        diff.setResolution(reason);
        diff.setVersion(0);
        diff.setCreateTime(LocalDateTime.now());
        diff.setUpdateTime(LocalDateTime.now());
        diffMapper.insert(diff);
        return diff;
    }

    private String evidenceJson(CreditPaymentOrder order, PaymentSettlementRecord record, String reason) {
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("reason", reason);
        evidence.put("localPaymentNo", order == null ? null : order.getPaymentNo());
        evidence.put("channelOrderNo", record == null ? null : record.getMerchantOrderNo());
        evidence.put("channelOriginalStatus", record == null ? null : record.getOriginalStatus());
        evidence.put("channelOccurredAt", record == null ? null : String.valueOf(record.getOccurredAt()));
        evidence.put("channelFinalTime", record == null ? null : String.valueOf(record.getFinalTime()));
        return jsonMapper.writeValueAsString(evidence);
    }

    private boolean manualRecoverable(CreditPaymentReconDiff diff) {
        if (!"STATUS_MISMATCH".equals(diff.getDiffType()) || diff.getPaymentOrderId() == null
            || !"NEW".equals(diff.getOwnership())
            || !"SUCCESS".equals(PaymentStateMachine.normalizeProviderStatus(diff.getChannelStatus()))
            || diff.getLocalAmount() == null || diff.getChannelAmount() == null
            || diff.getLocalAmount().compareTo(diff.getChannelAmount()) != 0
            || StringUtils.isNotBlank(diff.getLocalCurrency())
            && !Objects.equals(diff.getLocalCurrency(), diff.getChannelCurrency())
            || !Objects.equals(diff.getLocalMerchantId(), diff.getChannelMerchantId())) {
            return false;
        }
        return Set.of("CREATED", "WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING", "SUCCESS")
            .contains(diff.getLocalStatus());
    }

    private boolean amountMatches(String paymentType, BigDecimal localAmount, PaymentSettlementRecord record) {
        BigDecimal channelAmount = effectiveChannelAmount(record);
        BigDecimal channelOrderAmount = record.getAmount();
        if (channelAmount == null || channelOrderAmount != null && channelOrderAmount.compareTo(localAmount) != 0) {
            return false;
        }
        int comparison = localAmount.compareTo(channelAmount);
        if (comparison == 0) {
            return true;
        }
        BigDecimal tolerance = properties.getReconcile().getAmountTolerance();
        return "DOWN_PAYMENT".equals(paymentType) && properties.getReconcile().isApproved()
            && tolerance != null && tolerance.signum() > 0
            && channelAmount.subtract(localAmount).abs().compareTo(tolerance) <= 0;
    }

    private boolean scopeMatches(CreditPaymentOrder order, PaymentSettlementRecord record) {
        return Objects.equals(order.getMerchantId(), record.getMerchantId())
            && Objects.equals(order.getChannel(), upper(record.getChannel()));
    }

    private BigDecimal effectiveChannelAmount(PaymentSettlementRecord record) {
        return record.getReceivedAmount() != null ? record.getReceivedAmount() : record.getAmount();
    }

    private List<Integer> candidates(CreditPaymentOrder order, Map<String, List<Integer>> byTrade,
                                     Map<String, List<Integer>> byMerchantOrder,
                                     Map<String, List<Integer>> byRequest) {
        if (StringUtils.isNotBlank(order.getChannelTradeNo()) && byTrade.containsKey(order.getChannelTradeNo())) {
            return byTrade.get(order.getChannelTradeNo());
        }
        if (byMerchantOrder.containsKey(order.getPaymentNo())) {
            return byMerchantOrder.get(order.getPaymentNo());
        }
        if (byRequest.containsKey(order.getBusinessRequestNo())) {
            return byRequest.get(order.getBusinessRequestNo());
        }
        return List.of();
    }

    private void addIndex(Map<String, List<Integer>> index, String key, int position) {
        if (StringUtils.isNotBlank(key)) {
            index.computeIfAbsent(key, ignored -> new ArrayList<>()).add(position);
        }
    }

    private String localSnapshot(List<CreditPaymentOrder> orders) {
        StringBuilder builder = new StringBuilder();
        for (CreditPaymentOrder order : orders) {
            builder.append(order.getPaymentNo()).append('|').append(order.getStatus()).append('|')
                .append(order.getAmount().stripTrailingZeros().toPlainString()).append('|')
                .append(order.getCurrency()).append('|').append(order.getChannelTradeNo()).append('\n');
        }
        return builder.toString();
    }

    private String channelSnapshot(PaymentSettlementResponse snapshot) {
        StringBuilder builder = new StringBuilder(snapshot.getSnapshotVersion()).append('\n');
        List<PaymentSettlementRecord> sorted = new ArrayList<>(snapshot.getRecords());
        sorted.sort(java.util.Comparator.comparing(item -> StringUtils.blankToDefault(item.getChannelTradeNo(), "")));
        for (PaymentSettlementRecord record : sorted) {
            builder.append(record.getChannelTradeNo()).append('|').append(record.getStatus()).append('|')
                .append(effectiveChannelAmount(record) == null ? null : effectiveChannelAmount(record).stripTrailingZeros().toPlainString())
                .append('|').append(record.getCurrency()).append('|').append(record.getMerchantId()).append('\n');
        }
        return builder.toString();
    }

    private CreditPaymentReconDiff requireDiff(Long diffId) {
        CreditPaymentReconDiff diff = diffId == null ? null : diffMapper.selectById(diffId);
        if (diff == null) {
            throw new ServiceException("对账差异不存在");
        }
        return diff;
    }

    private CreditPaymentReconAction findActionRaw(String requestId) {
        return actionMapper.selectOne(Wrappers.<CreditPaymentReconAction>lambdaQuery()
            .eq(CreditPaymentReconAction::getRequestId, requestId));
    }

    private CreditPaymentReconDiff findAction(String requestId, Long diffId, String type, String operator) {
        CreditPaymentReconAction action = findActionRaw(requestId);
        if (action == null) {
            return null;
        }
        if (!Objects.equals(action.getDiffId(), diffId) || !type.equals(action.getActionType())
            || !Objects.equals(action.getOperatorId(), operator)) {
            throw new ServiceException("操作命令号已被其他人员或差异占用");
        }
        return requireDiff(diffId);
    }

    private void audit(Long diffId, String type, String operator, String role, String requestId,
                       String result, String detail) {
        CreditPaymentReconAction action = new CreditPaymentReconAction();
        action.setActionId(IdWorker.getId());
        action.setDiffId(diffId);
        action.setActionType(type);
        action.setOperatorId(operator);
        action.setOperatorRole(role);
        action.setRequestId(requestId);
        action.setDetail(PaymentPrivacy.safe(detail, 1000));
        action.setResult(result);
        action.setActionTime(LocalDateTime.now());
        action.setCreateTime(LocalDateTime.now());
        action.setUpdateTime(LocalDateTime.now());
        actionMapper.insert(action);
    }

    private void validateCommand(String requestId, String operator, String label) {
        if (StringUtils.isBlank(operator) || StringUtils.isBlank(requestId)
            || !requestId.matches("[A-Za-z0-9_.:\\-]{1,128}") || operator.length() > 64) {
            throw new ServiceException(label + "必须提供合法操作人和幂等命令号");
        }
    }

    private CreditPaymentReconBatchVo toBatchVo(CreditPaymentReconBatch source) {
        CreditPaymentReconBatchVo target = new CreditPaymentReconBatchVo();
        BeanUtils.copyProperties(source, target);
        return target;
    }

    private CreditPaymentReconDiffVo toDiffVo(CreditPaymentReconDiff source) {
        CreditPaymentReconDiffVo target = new CreditPaymentReconDiffVo();
        BeanUtils.copyProperties(source, target);
        return target;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.isNotBlank(value)) {
                return value;
            }
        }
        return null;
    }

    private static String upper(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private static String truncate(String value, int max) {
        return value == null ? null : value.substring(0, Math.min(value.length(), max));
    }

    private static String batchIdSuffix() {
        String id = String.valueOf(IdWorker.getId());
        return id.substring(Math.max(0, id.length() - 8));
    }

    private record AutoCandidate(Long diffId, Long paymentOrderId) {
    }
}
