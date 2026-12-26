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
import com.folypay.credit.core.payment.MockPaymentChannelGateway;
import com.folypay.credit.core.payment.PaymentChannelGateway;
import com.folypay.credit.core.payment.PaymentChannelRequest;
import com.folypay.credit.core.payment.PaymentChannelResponse;
import com.folypay.credit.core.payment.PaymentMockSwitch;
import com.folypay.credit.core.payment.PaymentPrivacy;
import com.folypay.credit.core.payment.PaymentStateMachine;
import com.folypay.credit.domain.CreditCustomerBank;
import com.folypay.credit.domain.CreditPaymentAttempt;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.bo.PaymentCreateBo;
import com.folypay.credit.domain.vo.CreditPaymentAttemptVo;
import com.folypay.credit.domain.vo.CreditPaymentEventVo;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.enums.PaymentStatusEnum;
import com.folypay.credit.mapper.CreditCustomerBankMapper;
import com.folypay.credit.mapper.CreditPaymentAttemptMapper;
import com.folypay.credit.mapper.CreditPaymentEventMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.notify.MallNotifyService;
import com.folypay.credit.service.IApproveLogService;
import com.folypay.credit.service.IPaymentApplicationService;
import com.folypay.credit.service.IPaymentPostingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 统一支付应用服务：外部调用与本地事务分离，所有结果通过条件状态迁移收敛。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentApplicationServiceImpl implements IPaymentApplicationService {

    private final CreditPaymentOrderMapper orderMapper;
    private final CreditPaymentAttemptMapper attemptMapper;
    private final CreditPaymentEventMapper eventMapper;
    private final CreditCustomerBankMapper bankMapper;
    private final CreditPaymentProperties properties;
    private final List<PaymentChannelGateway> gateways;
    private final PaymentMockSwitch paymentMockSwitch;
    private final IPaymentPostingService postingService;
    private final IApproveLogService approveLogService;
    private final MallNotifyService mallNotifyService;
    private final PlatformTransactionManager transactionManager;

    @Override
    public CreditPaymentOrderVo create(PaymentCreateBo bo) {
        validateAndNormalize(bo);
        CreditPaymentOrder existing = findByBusinessKey(bo.getPaymentType(), bo.getBusinessRequestNo());
        if (existing != null) {
            requireSameRequest(existing, bo);
            return toVo(existing);
        }
        RouteSelection selection = resolveRoute(bo.getPaymentType(), bo.getChannel());
        String settlementClabe = resolveSettlementClabe(bo, selection.route);
        LocalDateTime now = LocalDateTime.now();
        CreditPaymentOrder order = new CreditPaymentOrder();
        order.setPaymentOrderId(IdWorker.getId());
        order.setPaymentNo("P" + IdWorker.getId());
        order.setPaymentType(bo.getPaymentType());
        order.setBusinessRequestNo(bo.getBusinessRequestNo());
        order.setBusinessNo(bo.getBusinessNo());
        order.setBusinessId(bo.getBusinessId());
        order.setCustomerId(bo.getCustomerId());
        order.setCreditContractId(bo.getCreditContractId());
        order.setLoanApplyId(bo.getLoanApplyId());
        order.setLoanContractId(bo.getLoanContractId());
        order.setRepayApplyId(bo.getRepayApplyId());
        order.setPeriodNo(bo.getPeriodNo());
        order.setMallOrderNo(bo.getMallOrderNo());
        order.setAmount(bo.getAmount().setScale(2, RoundingMode.UNNECESSARY));
        order.setCurrency(bo.getCurrency());
        order.setChannel(selection.routeCode);
        order.setProvider(selection.provider);
        order.setMerchantId(selection.route.getMerchantId());
        order.setStatus(PaymentStatusEnum.CREATED.getCode());
        order.setChannelResult("NONE");
        order.setFinalFlag("N");
        order.setLocalPostingStatus("NONE");
        order.setRecoveryCount(0);
        order.setNextRecoveryTime(now.plus(recoveryBackoff()));
        order.setRetryOfOrderId(bo.getRetryOfOrderId());
        order.setVersion(0);
        order.setCreateTime(now);
        order.setUpdateTime(now);
        try {
            orderMapper.insert(order);
        } catch (DuplicateKeyException exception) {
            existing = findByBusinessKey(bo.getPaymentType(), bo.getBusinessRequestNo());
            if (existing == null) {
                throw new ServiceException("支付交易创建并发冲突,请按原请求号重试");
            }
            requireSameRequest(existing, bo);
            return toVo(existing);
        }

        long started = System.nanoTime();
        String requestNo = order.getPaymentNo() + ":CREATE";
        String digest = requestDigest(bo.getPaymentType(), bo.getBusinessRequestNo(), bo.getBusinessNo(),
            bo.getAmount(), bo.getCurrency(), order.getChannel(), order.getMerchantId());
        try {
            PaymentChannelResponse response = selection.gateway.create(toChannelRequest(
                order, requestNo, settlementClabe));
            return recordExternalResult(order.getPaymentOrderId(), "CREATE", requestNo, digest,
                response, elapsedMillis(started));
        } catch (RuntimeException exception) {
            return recordUnknownResult(order.getPaymentOrderId(), "CREATE", requestNo, digest,
                PaymentPrivacy.errorCode(exception), PaymentPrivacy.errorMessage(exception), elapsedMillis(started));
        }
    }

    @Override
    public CreditPaymentOrderVo getById(Long paymentOrderId) {
        return toVo(requireOrder(paymentOrderId));
    }

    @Override
    public CreditPaymentOrderVo getByPaymentNo(String paymentNo) {
        return toVo(requirePaymentNo(paymentNo));
    }

    @Override
    public CreditPaymentOrderVo getByBusinessRequest(String paymentType, String businessRequestNo) {
        CreditPaymentOrder order = findByBusinessKey(paymentType, businessRequestNo);
        return order == null ? null : toVo(order);
    }

    @Override
    public PageResult<CreditPaymentOrderVo> queryPage(String paymentType, String status, String businessNo,
                                                      PageQuery pageQuery) {
        var page = orderMapper.selectVoPage(pageQuery.build(), QueryBuilder.lambda(CreditPaymentOrder.class)
            .eqIfText(CreditPaymentOrder::getPaymentType, paymentType)
            .eqIfText(CreditPaymentOrder::getStatus, status)
            .likeIfText(CreditPaymentOrder::getBusinessNo, businessNo)
            .orderByDesc(CreditPaymentOrder::getPaymentOrderId)
            .build());
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public List<CreditPaymentAttemptVo> listAttempts(Long paymentOrderId) {
        requireOrder(paymentOrderId);
        return attemptMapper.selectVoList(QueryBuilder.lambda(CreditPaymentAttempt.class)
            .eq(CreditPaymentAttempt::getPaymentOrderId, paymentOrderId)
            .orderByAsc(CreditPaymentAttempt::getAttemptNo)
            .build());
    }

    @Override
    public List<CreditPaymentEventVo> listEvents(Long paymentOrderId) {
        requireOrder(paymentOrderId);
        return eventMapper.selectVoList(QueryBuilder.lambda(com.folypay.credit.domain.CreditPaymentEvent.class)
            .eq(com.folypay.credit.domain.CreditPaymentEvent::getPaymentOrderId, paymentOrderId)
            .orderByAsc(com.folypay.credit.domain.CreditPaymentEvent::getEventPk)
            .build());
    }

    @Override
    public CreditPaymentOrderVo recover(Long paymentOrderId) {
        CreditPaymentOrder order = requireOrder(paymentOrderId);
        if (PaymentStateMachine.terminal(order.getStatus())) {
            if (!"POSTED".equals(order.getLocalPostingStatus())) {
                attemptPosting(paymentOrderId);
            }
            return getById(paymentOrderId);
        }
        PaymentChannelGateway gateway = gateway(order.getProvider());
        String requestNo = order.getPaymentNo() + ":QUERY:" + IdWorker.getId();
        String digest = requestDigest(order.getPaymentType(), order.getBusinessRequestNo(), order.getBusinessNo(),
            order.getAmount(), order.getCurrency(), order.getChannel(), order.getMerchantId());
        long started = System.nanoTime();
        try {
            PaymentChannelResponse response = gateway.query(toChannelRequest(order, requestNo, null));
            return recordExternalResult(paymentOrderId, "QUERY", requestNo, digest,
                response, elapsedMillis(started));
        } catch (RuntimeException exception) {
            return recordUnknownResult(paymentOrderId, "QUERY", requestNo, digest,
                PaymentPrivacy.errorCode(exception), PaymentPrivacy.errorMessage(exception), elapsedMillis(started));
        }
    }

    @Override
    public int recoverDue(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        LocalDateTime now = LocalDateTime.now();
        List<CreditPaymentOrder> due = orderMapper.selectList(Wrappers.<CreditPaymentOrder>lambdaQuery()
            .and(wrapper -> wrapper
                .in(CreditPaymentOrder::getStatus, "CREATED", "WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING")
                .or().in(CreditPaymentOrder::getLocalPostingStatus, "PENDING", "PROCESSING", "FAILED"))
            .and(wrapper -> wrapper.isNull(CreditPaymentOrder::getNextRecoveryTime)
                .or().le(CreditPaymentOrder::getNextRecoveryTime, now))
            .orderByAsc(CreditPaymentOrder::getPaymentOrderId)
            .last("limit " + limit));
        int processed = 0;
        for (CreditPaymentOrder order : due) {
            try {
                recover(order.getPaymentOrderId());
                processed++;
            } catch (RuntimeException exception) {
                log.warn("支付交易恢复失败 paymentOrderId={} code={}",
                    order.getPaymentOrderId(), PaymentPrivacy.errorCode(exception));
            }
        }
        return processed;
    }

    @Override
    public CreditPaymentOrderVo recordExternalResult(Long paymentOrderId, String operation, String requestNo,
                                                     String requestDigest, PaymentChannelResponse response,
                                                     long durationMs) {
        for (int retry = 0; retry < 4; retry++) {
            try {
                Boolean applied = transaction().execute(status ->
                    applyResultInTransaction(paymentOrderId, operation, requestNo, requestDigest,
                        response, durationMs));
                if (Boolean.TRUE.equals(applied)) {
                    attemptPostingIfNeeded(paymentOrderId);
                }
                return getById(paymentOrderId);
            } catch (DuplicateKeyException | ConcurrentPaymentUpdateException exception) {
                if (retry == 3) {
                    throw new ServiceException("支付结果并发更新未能收敛,请按原交易号查单");
                }
            }
        }
        return getById(paymentOrderId);
    }

    @Override
    public CreditPaymentOrderVo recordUnknownResult(Long paymentOrderId, String operation, String requestNo,
                                                    String requestDigest, String errorCode, String errorSummary,
                                                    long durationMs) {
        PaymentChannelResponse unknown = new PaymentChannelResponse();
        unknown.setStatus(PaymentStatusEnum.UNKNOWN.getCode());
        unknown.setChannelStatus(errorCode);
        unknown.setFailureCode(errorCode);
        unknown.setFailureMessage(errorSummary == null ? "provider result unknown" : errorSummary);
        return recordExternalResult(paymentOrderId, operation, requestNo, requestDigest, unknown, durationMs);
    }

    @Override
    public CreditPaymentOrderVo refreshInstruction(Long paymentOrderId) {
        CreditPaymentOrder order = requireOrder(paymentOrderId);
        if (PaymentStateMachine.terminal(order.getStatus())) {
            return toVo(order);
        }
        PaymentChannelGateway gateway = gateway(order.getProvider());
        String requestNo = order.getPaymentNo() + ":INSTRUCTION:" + IdWorker.getId();
        String digest = requestDigest(order.getPaymentType(), order.getBusinessRequestNo(), order.getBusinessNo(),
            order.getAmount(), order.getCurrency(), order.getChannel(), order.getMerchantId());
        long started = System.nanoTime();
        try {
            PaymentChannelResponse response = gateway.instruction(toChannelRequest(order, requestNo, null));
            return recordExternalResult(paymentOrderId, "INSTRUCTION", requestNo, digest,
                response, elapsedMillis(started));
        } catch (RuntimeException exception) {
            return recordUnknownResult(paymentOrderId, "INSTRUCTION", requestNo, digest,
                PaymentPrivacy.errorCode(exception), PaymentPrivacy.errorMessage(exception), elapsedMillis(started));
        }
    }

    @Override
    public CreditPaymentOrderVo retryLocalPosting(Long paymentOrderId) {
        CreditPaymentOrder order = requireOrder(paymentOrderId);
        if (!PaymentStatusEnum.SUCCESS.getCode().equals(order.getStatus())) {
            throw new ServiceException("仅在渠道最终成功后允许重试本地账务/核销联动");
        }
        if (!"POSTED".equals(order.getLocalPostingStatus())) {
            attemptPosting(paymentOrderId);
        }
        return getById(paymentOrderId);
    }

    @Override
    public CreditPaymentOrderVo approveReconcileRecovery(Long paymentOrderId, String operator,
                                                         String approvalReference) {
        if (StringUtils.isBlank(operator) || StringUtils.isBlank(approvalReference)) {
            throw new ServiceException("人工恢复必须提供授权操作人和批准依据");
        }
        CreditPaymentOrder order = requireOrder(paymentOrderId);
        if (PaymentStatusEnum.SUCCESS.getCode().equals(order.getStatus())) {
            return retryLocalPosting(paymentOrderId);
        }
        if (PaymentStateMachine.terminal(order.getStatus())) {
            throw new ServiceException("渠道已确定失败或过期,人工命令不得强制成功或重复扣款");
        }
        return recover(paymentOrderId);
    }

    private Boolean applyResultInTransaction(Long paymentOrderId, String operation, String requestNo,
                                             String requestDigest, PaymentChannelResponse response,
                                             long durationMs) {
        CreditPaymentOrder order = requireOrder(paymentOrderId);
        CreditPaymentAttempt duplicate = attemptMapper.selectOne(Wrappers.<CreditPaymentAttempt>lambdaQuery()
            .eq(CreditPaymentAttempt::getRequestNo, requestNo));
        if (duplicate != null) {
            return false;
        }
        long attemptCount = attemptMapper.selectCount(Wrappers.<CreditPaymentAttempt>lambdaQuery()
            .eq(CreditPaymentAttempt::getPaymentOrderId, paymentOrderId));
        LocalDateTime now = LocalDateTime.now();
        CreditPaymentAttempt attempt = new CreditPaymentAttempt();
        attempt.setAttemptId(IdWorker.getId());
        attempt.setPaymentOrderId(paymentOrderId);
        attempt.setAttemptNo(Math.toIntExact(attemptCount + 1));
        attempt.setOperation(operation);
        attempt.setRequestNo(requestNo);
        attempt.setRequestDigest(requestDigest);
        String responseStatus = PaymentStateMachine.normalizeProviderStatus(response == null ? null : response.getStatus());
        attempt.setResultStatus(PaymentStatusEnum.UNKNOWN.getCode().equals(responseStatus) ? "UNKNOWN" : "CALL_SUCCEEDED");
        attempt.setChannelStatus(PaymentPrivacy.safe(response == null ? null : response.getChannelStatus(), 64));
        attempt.setChannelTradeNo(response == null ? null : response.getChannelTradeNo());
        if (response != null && PaymentStatusEnum.UNKNOWN.getCode().equals(responseStatus)) {
            attempt.setErrorCode(PaymentPrivacy.safe(response.getFailureCode(), 64));
            attempt.setErrorMessage(PaymentPrivacy.safe(response.getFailureMessage(), 500));
        }
        attempt.setHttpStatus(response == null ? null : response.getHttpStatus());
        attempt.setDurationMs(durationMs);
        attempt.setOccurredTime(now);
        attempt.setCreateTime(now);
        attempt.setUpdateTime(now);
        attemptMapper.insert(attempt);

        boolean changed = applyResponse(order, response, operation, now);
        if (changed) {
            updateOrder(order);
        }
        return changed || PaymentStateMachine.terminal(order.getStatus());
    }

    private boolean applyResponse(CreditPaymentOrder order, PaymentChannelResponse response,
                                  String operation, LocalDateTime now) {
        if (response == null) {
            response = new PaymentChannelResponse();
            response.setStatus(PaymentStatusEnum.UNKNOWN.getCode());
        }
        String target = PaymentStateMachine.normalizeProviderStatus(response.getStatus());
        boolean wasTerminal = PaymentStateMachine.terminal(order.getStatus());
        if (wasTerminal) {
            // 终态后到达的重复/乱序事件只留技术尝试，不改交易。
            return false;
        }
        if (!PaymentStateMachine.canTransition(order.getStatus(), target)) {
            return false;
        }
        boolean changed = !Objects.equals(order.getStatus(), target);
        order.setStatus(target);
        if (StringUtils.isNotBlank(response.getChannelTradeNo())) {
            order.setChannelTradeNo(response.getChannelTradeNo());
        }
        if (StringUtils.isNotBlank(response.getPayUrl())) {
            String payUrl = safePaymentUrl(response.getPayUrl());
            if (payUrl != null) {
                order.setPayUrl(payUrl);
            }
        }
        if (StringUtils.isNotBlank(response.getPaymentInstruction())) {
            order.setPaymentInstruction(PaymentPrivacy.safe(response.getPaymentInstruction(), 2000));
        }
        if (StringUtils.isNotBlank(response.getReferenceNo())) {
            order.setReferenceNo(response.getReferenceNo());
        }
        if (response.getValidUntil() != null) {
            order.setValidUntil(response.getValidUntil());
        }
        if (response.getReceivedAmount() != null) {
            order.setReceivedAmount(response.getReceivedAmount());
        }
        if (response.getFeeAmount() != null) {
            order.setFeeAmount(response.getFeeAmount());
        }
        if (response.getTaxAmount() != null) {
            order.setTaxAmount(response.getTaxAmount());
        }
        boolean currencyMismatch = StringUtils.isNotBlank(response.getCurrency())
            && !response.getCurrency().equals(order.getCurrency());
        boolean amountMismatch = response.getAmount() != null
            && response.getAmount().compareTo(order.getAmount()) != 0;
        if (amountMismatch) {
            order.setFailureCode("AMOUNT_MISMATCH");
            order.setFailureMessage("渠道返回的本金/批准金额与本地交易不一致");
        }
        if (currencyMismatch) {
            // 先保留渠道币种作为对账证据，是否可入账由后续校验决定；不覆盖本地应付币种。
            order.setFailureCode("CURRENCY_MISMATCH");
            order.setFailureMessage("渠道币种与本地交易不一致");
        }
        if (PaymentStateMachine.terminal(target)) {
            if (PaymentStatusEnum.SUCCESS.getCode().equals(target)) {
                order.setChannelResult("SUCCESS");
                order.setFinalFlag("Y");
                if (order.getReceivedAmount() == null) {
                    order.setReceivedAmount(order.getAmount());
                }
                if (!currencyMismatch && !amountMismatch) {
                    order.setFailureCode(null);
                    order.setFailureMessage(null);
                }
            } else {
                order.setChannelResult(PaymentStateMachine.channelResult(target));
                order.setFinalFlag("Y");
                order.setFailureCode(PaymentPrivacy.safe(response.getFailureCode(), 64));
                order.setFailureMessage(PaymentPrivacy.safe(response.getFailureMessage(), 500));
            }
            order.setFinalTime(response.getFinalTime() == null ? now : response.getFinalTime());
            order.setNextRecoveryTime(now);
        } else {
            order.setChannelResult("NONE");
            order.setFinalFlag("N");
            if (StringUtils.isNotBlank(response.getFailureCode())
                && StringUtils.isBlank(order.getFailureCode())) {
                order.setFailureCode(PaymentPrivacy.safe(response.getFailureCode(), 64));
                order.setFailureMessage(PaymentPrivacy.safe(response.getFailureMessage(), 500));
            }
            order.setNextRecoveryTime(now.plus(recoveryBackoff()));
        }
        if (order.getAcceptedTime() == null && !PaymentStatusEnum.CREATED.getCode().equals(target)) {
            order.setAcceptedTime(now);
        }
        if ("QUERY".equals(operation)) {
            order.setRecoveryCount((order.getRecoveryCount() == null ? 0 : order.getRecoveryCount()) + 1);
            order.setLastRecoveryTime(now);
        }
        if (PaymentStateMachine.terminal(target)) {
            order.setNextRecoveryTime(now);
            if (PaymentStatusEnum.SUCCESS.getCode().equals(target)) {
                order.setLocalPostingStatus("PENDING");
            } else if ("DOWN_PAYMENT".equals(order.getPaymentType())) {
                order.setLocalPostingStatus("POSTED");
                order.setPostedTime(now);
            } else if ("NONE".equals(order.getLocalPostingStatus())
                || order.getLocalPostingStatus() == null) {
                order.setLocalPostingStatus("PENDING");
            }
        }
        if ("DOWN_PAYMENT".equals(order.getPaymentType()) && changed
            && !PaymentStatusEnum.SUCCESS.getCode().equals(target)) {
            mallNotifyService.notifyDownPaymentResult(order);
        }
        if (changed) {
            order.setUpdateTime(now);
        }
        return changed || "QUERY".equals(operation) || !Objects.equals(order.getLocalPostingStatus(), null);
    }

    private void updateOrder(CreditPaymentOrder order) {
        if (orderMapper.updateById(order) == 0) {
            throw new ConcurrentPaymentUpdateException();
        }
    }

    private void attemptPostingIfNeeded(Long paymentOrderId) {
        CreditPaymentOrder current = requireOrder(paymentOrderId);
        if (PaymentStateMachine.terminal(current.getStatus())
            && !"POSTED".equals(current.getLocalPostingStatus())) {
            attemptPosting(paymentOrderId);
        }
    }

    private void attemptPosting(Long paymentOrderId) {
        try {
            postingService.processTerminal(paymentOrderId);
        } catch (RuntimeException exception) {
            String code = exception instanceof com.folypay.credit.core.payment.PaymentPostingException posting
                ? posting.getErrorCode() : PaymentPrivacy.errorCode(exception);
            String message = PaymentPrivacy.errorMessage(exception);
            postingService.markPostingFailed(paymentOrderId, code, message);
            log.warn("支付本地联动未完成 paymentOrderId={} code={} error={}",
                paymentOrderId, code, message);
        }
    }

    private PaymentChannelResponse invokeForGateway(CreditPaymentOrder order) {
        return gateway(order.getProvider()).query(toChannelRequest(order,
            order.getPaymentNo() + ":QUERY:" + IdWorker.getId(), null));
    }

    private PaymentChannelGateway gateway(String provider) {
        String wanted = provider == null ? "" : provider.trim().toUpperCase(Locale.ROOT);
        return gateways.stream().filter(item -> wanted.equals(item.providerCode().toUpperCase(Locale.ROOT)))
            .findFirst().orElseThrow(() -> new ServiceException("支付渠道适配器未启用"));
    }

    private RouteSelection resolveRoute(String paymentType, String requestedChannel) {
        String wantedChannel = requestedChannel == null ? "" : requestedChannel.trim().toUpperCase(Locale.ROOT);
        RouteSelection mockRoute = resolveMockRoute(paymentType, wantedChannel);
        if (mockRoute != null) {
            return mockRoute;
        }
        for (CreditPaymentProperties.Channel route : properties.getChannels()) {
            if (route == null || !route.isEnabled()) {
                continue;
            }
            String code = route.getCode() == null ? "" : route.getCode().trim().toUpperCase(Locale.ROOT);
            if (!wantedChannel.isEmpty() && !wantedChannel.equals(code)) {
                continue;
            }
            if (!"MX".equalsIgnoreCase(route.getCountry())
                || route.getPaymentTypes() == null || route.getPaymentTypes().stream()
                .map(item -> item == null ? "" : item.trim().toUpperCase(Locale.ROOT))
                .noneMatch(paymentType::equals)) {
                continue;
            }
            String provider = route.getProvider() == null ? "" : route.getProvider().trim().toUpperCase(Locale.ROOT);
            PaymentChannelGateway gateway;
            try {
                gateway = gateway(provider);
            } catch (ServiceException exception) {
                continue;
            }
            if (!gateway.supports(code)) {
                continue;
            }
            return new RouteSelection(route, code, provider, gateway);
        }
        throw new ServiceException("支付渠道未配置、未启用或不支持该业务类型");
    }

    private RouteSelection resolveMockRoute(String paymentType, String wantedChannel) {
        if (!paymentMockSwitch.enabled()) {
            return null;
        }
        String code = wantedChannel.isEmpty()
            ? ("DOWN_PAYMENT".equals(paymentType) ? "PAY_PAGE" : "SPEI")
            : wantedChannel;
        if (!SetHolder.CHANNELS.contains(code)) {
            return null;
        }
        PaymentChannelGateway mock;
        try {
            mock = gateway(MockPaymentChannelGateway.PROVIDER);
        } catch (ServiceException exception) {
            throw new ServiceException("支付Mock适配器未启用或当前环境不可用");
        }
        if (!mock.supports(code)) {
            throw new ServiceException("支付Mock渠道不支持该渠道类型");
        }
        CreditPaymentProperties.Channel route = new CreditPaymentProperties.Channel();
        route.setCode(code);
        route.setProvider(MockPaymentChannelGateway.PROVIDER);
        route.setMerchantId("MOCK");
        route.setCountry("MX");
        route.setEnabled(true);
        route.setPaymentTypes(List.of(paymentType));
        return new RouteSelection(route, code, MockPaymentChannelGateway.PROVIDER, mock);
    }

    private String resolveSettlementClabe(PaymentCreateBo bo, CreditPaymentProperties.Channel route) {
        if (!"DISBURSEMENT".equals(bo.getPaymentType())) {
            return null;
        }
        String clabe = bo.getSettlementClabe();
        if (StringUtils.isBlank(clabe) && bo.getCustomerId() != null) {
            List<CreditCustomerBank> banks = bankMapper.selectList(Wrappers.<CreditCustomerBank>lambdaQuery()
                .eq(CreditCustomerBank::getCustomerId, bo.getCustomerId())
                .orderByAsc(CreditCustomerBank::getId));
            if (!banks.isEmpty()) {
                clabe = banks.getFirst().getClabe();
            }
        }
        if (StringUtils.isBlank(clabe) && "CASHIER".equalsIgnoreCase(route.getProvider())) {
            throw new ServiceException("放款收款账户缺失,未发起真实交易");
        }
        if (StringUtils.isNotBlank(clabe) && !clabe.matches("\\d{18}")) {
            throw new ServiceException("放款收款CLABE格式错误");
        }
        return clabe;
    }

    private PaymentChannelRequest toChannelRequest(CreditPaymentOrder order, String requestNo,
                                                   String settlementClabe) {
        PaymentChannelRequest request = new PaymentChannelRequest();
        request.setProvider(order.getProvider());
        request.setChannel(order.getChannel());
        request.setMerchantId(order.getMerchantId());
        request.setPaymentNo(order.getPaymentNo());
        request.setPaymentType(order.getPaymentType());
        request.setBusinessRequestNo(order.getBusinessRequestNo());
        request.setBusinessNo(order.getBusinessNo());
        request.setAmount(order.getAmount());
        request.setCurrency(order.getCurrency());
        request.setRequestNo(requestNo);
        request.setChannelTradeNo(order.getChannelTradeNo());
        request.setReferenceNo(order.getReferenceNo());
        request.setCustomerId(order.getCustomerId() == null ? null : String.valueOf(order.getCustomerId()));
        request.setPeriodNo(order.getPeriodNo());
        request.setOccurredAt(LocalDateTime.now());
        request.setSettlementClabe(settlementClabe);
        return request;
    }

    private CreditPaymentOrder findByBusinessKey(String type, String requestNo) {
        return orderMapper.selectOne(Wrappers.<CreditPaymentOrder>lambdaQuery()
            .eq(CreditPaymentOrder::getPaymentType, type)
            .eq(CreditPaymentOrder::getBusinessRequestNo, requestNo));
    }

    private CreditPaymentOrder requireOrder(Long paymentOrderId) {
        CreditPaymentOrder order = paymentOrderId == null ? null : orderMapper.selectById(paymentOrderId);
        if (order == null) {
            throw new ServiceException("支付交易不存在");
        }
        return order;
    }

    private CreditPaymentOrder requirePaymentNo(String paymentNo) {
        CreditPaymentOrder order = StringUtils.isBlank(paymentNo) ? null
            : orderMapper.selectOne(Wrappers.<CreditPaymentOrder>lambdaQuery()
            .eq(CreditPaymentOrder::getPaymentNo, paymentNo));
        if (order == null) {
            throw new ServiceException("支付交易不存在");
        }
        return order;
    }

    private void validateAndNormalize(PaymentCreateBo bo) {
        if (bo == null) {
            throw new ServiceException("支付交易创建请求不能为空");
        }
        bo.setPaymentType(upper(bo.getPaymentType()));
        bo.setCurrency(upper(bo.getCurrency()));
        bo.setChannel(StringUtils.isBlank(bo.getChannel()) ? null : upper(bo.getChannel()));
        if (StringUtils.isBlank(bo.getPaymentType()) || !SetHolder.PAYMENT_TYPES.contains(bo.getPaymentType())) {
            throw new ServiceException("支付业务类型不合法");
        }
        if (StringUtils.isBlank(bo.getBusinessRequestNo())
            || !bo.getBusinessRequestNo().matches("[A-Za-z0-9_.:\\-]{1,128}")) {
            throw new ServiceException("支付业务请求号不合法");
        }
        if (StringUtils.isBlank(bo.getBusinessNo()) || bo.getBusinessNo().length() > 128) {
            throw new ServiceException("支付业务单号不合法");
        }
        if (bo.getAmount() == null || bo.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("支付金额必须大于零");
        }
        if (bo.getAmount().stripTrailingZeros().scale() > 2) {
            throw new ServiceException("支付金额超出批准的最小货币单位精度");
        }
        if (!"MXN".equals(bo.getCurrency())) {
            throw new ServiceException("当前分期业务仅支持MXN");
        }
        if (bo.getChannel() != null && !SetHolder.CHANNELS.contains(bo.getChannel())) {
            throw new ServiceException("支付渠道不合法");
        }
        if (bo.getRetryOfOrderId() != null && bo.getRetryOfOrderId().equals(bo.getBusinessId())) {
            throw new ServiceException("支付重试关联不合法");
        }
    }

    private void requireSameRequest(CreditPaymentOrder existing, PaymentCreateBo bo) {
        boolean same = existing.getAmount() != null && existing.getAmount().compareTo(bo.getAmount()) == 0
            && Objects.equals(existing.getBusinessNo(), bo.getBusinessNo())
            && Objects.equals(existing.getCurrency(), bo.getCurrency())
            && Objects.equals(existing.getBusinessId(), bo.getBusinessId())
            && Objects.equals(existing.getCustomerId(), bo.getCustomerId())
            && Objects.equals(existing.getCreditContractId(), bo.getCreditContractId())
            && Objects.equals(existing.getLoanApplyId(), bo.getLoanApplyId())
            && Objects.equals(existing.getLoanContractId(), bo.getLoanContractId())
            && Objects.equals(existing.getRepayApplyId(), bo.getRepayApplyId())
            && Objects.equals(existing.getPeriodNo(), bo.getPeriodNo())
            && Objects.equals(existing.getMallOrderNo(), bo.getMallOrderNo())
            && (bo.getChannel() == null || Objects.equals(existing.getChannel(), bo.getChannel()));
        if (!same) {
            String summary = "支付请求号冲突 type=" + bo.getPaymentType()
                + " requestNo=" + bo.getBusinessRequestNo();
            approveLogService.recordIndependent("PAYMENT", existing.getPaymentOrderId(),
                existing.getPaymentNo(), "PAYMENT_SECURITY", "payment-api",
                "IDEMPOTENCY_CONFLICT", summary, null);
            throw new ServiceException("同一支付业务请求号被用于不一致的业务类型、金额、币种或业务归属");
        }
    }

    private CreditPaymentOrderVo toVo(CreditPaymentOrder source) {
        CreditPaymentOrderVo target = new CreditPaymentOrderVo();
        BeanUtils.copyProperties(source, target);
        return target;
    }

    private String requestDigest(String paymentType, String requestNo, String businessNo, BigDecimal amount,
                                 String currency, String channel, String merchantId) {
        return EncryptUtils.encryptBySha256(String.join("|", paymentType, requestNo, businessNo,
            amount.stripTrailingZeros().toPlainString(), currency, channel, merchantId));
    }

    private Duration recoveryBackoff() {
        Duration configured = properties.getRecoveryBackoff();
        return configured == null || configured.isNegative() || configured.isZero()
            ? Duration.ofMinutes(2) : configured;
    }

    private static long elapsedMillis(long startedNanos) {
        return Math.max(0, (System.nanoTime() - startedNanos) / 1_000_000L);
    }

    private static String upper(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private static String safePaymentUrl(String value) {
        if (value == null || value.length() > 1000 || value.chars().anyMatch(character ->
            character == '\r' || character == '\n')) {
            return null;
        }
        try {
            java.net.URI uri = java.net.URI.create(value);
            return StringUtils.isNotBlank(uri.getHost())
                && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                ? value : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private TransactionTemplate transaction() {
        return new TransactionTemplate(transactionManager);
    }

    private static final class SetHolder {
        private static final java.util.Set<String> PAYMENT_TYPES =
            java.util.Set.of("DOWN_PAYMENT", "DISBURSEMENT", "REPAYMENT");
        private static final java.util.Set<String> CHANNELS =
            java.util.Set.of("SPEI", "OXXO", "CARD", "PAY_PAGE");
    }

    private record RouteSelection(CreditPaymentProperties.Channel route, String routeCode,
                                  String provider, PaymentChannelGateway gateway) {
    }

    private static final class ConcurrentPaymentUpdateException extends RuntimeException {
    }
}
