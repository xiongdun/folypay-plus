package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentVo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.api.domain.RemoteRepayPlanVo;
import com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.bo.MallOrderBo;
import com.folypay.mall.domain.vo.MallOrderItemVo;
import com.folypay.mall.domain.vo.MallOrderVo;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.common.satoken.utils.LoginHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 订单Service业务层处理(后台查询与处理、订单取消与库存回补)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class MallOrderServiceImpl implements IMallOrderService {

    @Autowired(required = false)
    private com.folypay.mall.purchase.service.PurchaseProcessLifecycleService purchaseProcessLifecycleService;

    @Autowired(required = false)
    private com.folypay.mall.purchase.mapper.MallCollectionOrderMapper collectionOrderMapper;

    /**
     * 取消方:后台
     */
    static final String CANCEL_BY_ADMIN = "ADMIN";
    /**
     * 取消方:客户
     */
    static final String CANCEL_BY_CUSTOMER = "CUSTOMER";

    private final MallOrderMapper orderMapper;
    private final MallOrderItemMapper orderItemMapper;
    private final MallGoodsMapper goodsMapper;
    private final MallCreditService mallCreditService;

    /**
     * 分页查询订单列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 订单分页列表
     */
    @Override
    public PageResult<MallOrderVo> queryPageList(MallOrderBo bo, PageQuery pageQuery) {
        Page<MallOrderVo> result = orderMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        reconcileSettlementsOnRead(result.getRecords());
        fillItems(result.getRecords());
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    private LambdaQueryWrapper<MallOrder> buildQueryWrapper(MallOrderBo bo) {
        return QueryBuilder.lambda(MallOrder.class)
            .likeIfText(MallOrder::getOrderNo, bo.getOrderNo())
            .eqIfPresent(MallOrder::getUserId, bo.getUserId())
            .eqIfPresent(MallOrder::getStoreId, bo.getStoreId())
            .eqIfText(MallOrder::getStatus, bo.getStatus())
            .eqIfText(MallOrder::getPayType, bo.getPayType())
            .orderByDesc(MallOrder::getOrderId)
            .build();
    }

    /**
     * 查询订单详情
     *
     * @param orderId 订单ID
     * @return 订单详情
     */
    @Override
    public MallOrderVo queryById(Long orderId) {
        MallOrderVo order = orderMapper.selectVoById(orderId);
        if (order != null) {
            reconcileSettlementOnRead(order);
            fillItems(List.of(order));
        }
        return order;
    }

    /**
     * 将订单标记为已完成
     *
     * @param orderId 订单ID
     * @return 是否处理成功
     */
    @Override
    public Boolean complete(Long orderId) {
        MallOrder order = requireUnpaid(orderId);
        if (order.getPurchaseProcessId() != null) {
            throw new ServiceException("流程订单需按收款和交付事实完成，不能直接标记完成");
        }
        order.setStatus(OrderStatusEnum.COMPLETED.getCode());
        order.setFinishTime(MallTime.now());
        return orderMapper.updateById(order) > 0;
    }

    /**
     * 分期订单交付: 先持久化交付事实和稳定请求号，再在事务外触发或恢复用信。
     *
     * @param orderId 订单ID
     * @return 是否已受理交付或已处于后续状态
     */
    @Override
    public Boolean deliver(Long orderId) {
        MallOrder order = requireOrder(orderId);
        if (order.getPurchaseProcessId() != null) {
            throw new ServiceException("流程订单请使用销售流程交付入口");
        }
        if (OrderStatusEnum.REPAYING.getCode().equals(order.getStatus())
            || OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus())) {
            return true;
        }
        if (isInstallment(order) && order.getDownPayment() != null
            && order.getDownPayment().compareTo(java.math.BigDecimal.ZERO) > 0
            && !"SUCCESS".equals(order.getDownPaymentStatus())) {
            throw new ServiceException("首付尚未最终确认,不允许交付或发起用信放款");
        }
        if (OrderStatusEnum.CREDIT_APPROVED.getCode().equals(order.getStatus())) {
            String loanRequestId = StringUtils.blankToDefault(order.getLoanRequestId(), "LR" + order.getOrderNo());
            int updated = orderMapper.update(null,
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
                    .set(MallOrder::getStatus, OrderStatusEnum.DISBURSING.getCode())
                    .set(MallOrder::getLoanRequestId, loanRequestId)
                    .set(MallOrder::getDeliverTime, MallTime.now())
                    .eq(MallOrder::getOrderId, orderId)
                    .eq(MallOrder::getStatus, OrderStatusEnum.CREDIT_APPROVED.getCode()));
            if (updated > 0) {
                order.setStatus(OrderStatusEnum.DISBURSING.getCode());
                order.setLoanRequestId(loanRequestId);
                order.setDeliverTime(MallTime.now());
            } else {
                order = requireOrder(orderId);
            }
        }
        if (!OrderStatusEnum.DISBURSING.getCode().equals(order.getStatus())) {
            throw new ServiceException("当前订单状态不允许交付,状态:" + order.getStatus());
        }
        if (StringUtils.isBlank(order.getLoanRequestId())) {
            throw new ServiceException("订单缺少用信请求号,无法恢复交付");
        }
        try {
            RemoteLoanApplyVo result = mallCreditService.applyInstallmentLoan(order);
            if (result != null) {
                applyLoanResult(order.getOrderNo(), order.getLoanRequestId(), result.getStatus(),
                    result.getBillNo(), result.getMessage());
            }
        } catch (RuntimeException exception) {
            log.warn("交付用信调用结果未知,等待主动对账恢复,orderNo={},loanRequestId={}",
                order.getOrderNo(), order.getLoanRequestId());
        }
        return true;
    }

    @Override
    public void applyLoanResult(String orderNo, String loanRequestId, String status, String billNo, String message) {
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null) {
            log.warn("用信结果回写未找到订单,orderNo={}", orderNo);
            return;
        }
        if (OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            log.warn("已取消订单收到迟到用信结果,保持取消状态,orderNo={},result={}", orderNo, status);
            return;
        }
        if (StringUtils.isBlank(loanRequestId) || StringUtils.notEquals(loanRequestId, order.getLoanRequestId())) {
            log.warn("用信结果请求号不匹配,orderNo={},expected={},actual={}",
                orderNo, order.getLoanRequestId(), loanRequestId);
            return;
        }
        if (OrderStatusEnum.REPAYING.getCode().equals(order.getStatus()) && !"SUCCESS".equals(status)) {
            log.warn("还款中订单收到乱序用信中间态,保持当前状态,orderNo={},result={}", orderNo, status);
            return;
        }
        if ("SUCCESS".equals(status)) {
            if (StringUtils.isBlank(billNo)) {
                log.warn("放款成功结果缺少借据编号,orderNo={},loanRequestId={}", orderNo, loanRequestId);
                return;
            }
            if (OrderStatusEnum.REPAYING.getCode().equals(order.getStatus())) {
                if (StringUtils.notEquals(billNo, order.getBillNo())) {
                    log.error("还款中订单收到不同借据编号,orderNo={},current={},incoming={}",
                        orderNo, order.getBillNo(), billNo);
                }
                return;
            }
            orderMapper.update(null,
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
                    .set(MallOrder::getStatus, OrderStatusEnum.REPAYING.getCode())
                    .set(MallOrder::getBillNo, billNo)
                    .set(MallOrder::getFinishTime, MallTime.now())
                    .set(MallOrder::getRepayStartTime, MallTime.now())
                    .set(MallOrder::getLoanResultMessage, message)
                    .eq(MallOrder::getOrderId, order.getOrderId())
                    .eq(MallOrder::getLoanRequestId, loanRequestId)
                    .in(MallOrder::getStatus, OrderStatusEnum.CREDIT_APPROVED.getCode(),
                        OrderStatusEnum.DISBURSING.getCode()));
            return;
        }
        if ("REJECTED".equals(status)) {
            orderMapper.update(null,
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
                    .set(MallOrder::getStatus, OrderStatusEnum.LOAN_REJECTED.getCode())
                    .set(MallOrder::getLoanResultMessage, message)
                    .eq(MallOrder::getOrderId, order.getOrderId())
                    .eq(MallOrder::getLoanRequestId, loanRequestId)
                    .eq(MallOrder::getStatus, OrderStatusEnum.DISBURSING.getCode()));
            return;
        }
        orderMapper.update(null,
            com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
                .set(MallOrder::getStatus, OrderStatusEnum.DISBURSING.getCode())
                .set(MallOrder::getLoanResultMessage, message)
                .eq(MallOrder::getOrderId, order.getOrderId())
                .eq(MallOrder::getLoanRequestId, loanRequestId)
                .in(MallOrder::getStatus, OrderStatusEnum.CREDIT_APPROVED.getCode(),
                    OrderStatusEnum.DISBURSING.getCode()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyDownPaymentResult(RemoteInstallmentDownPaymentResultBo result) {
        if (result == null || StringUtils.isBlank(result.getOrderNo()) || StringUtils.isBlank(result.getPaymentNo())) {
            return;
        }
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, result.getOrderNo()).one();
        if (order == null || !isInstallment(order)
            || OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            log.warn("首付结果未匹配到可处理分期订单,orderNo={}", result.getOrderNo());
            return;
        }
        if (result.getCustomerId() != null && !Objects.equals(result.getCustomerId(), order.getUserId())) {
            boolean versionedOwnerMatched = false;
            if (order.getPurchaseProcessId() != null) {
                var creditState = mallCreditService.getCreditGrantState(order.getOrderNo(), order.getUserId());
                versionedOwnerMatched = creditState != null
                    && Objects.equals(result.getCustomerId(), creditState.getCreditCustomerId());
            }
            if (!versionedOwnerMatched) {
                log.warn("首付结果客户归属不一致,orderNo={}", result.getOrderNo());
                return;
            }
        }
        String current = StringUtils.blankToDefault(order.getDownPaymentStatus(), "NOT_STARTED");
        String incoming = StringUtils.blankToDefault(result.getResult(), "UNKNOWN").toUpperCase(java.util.Locale.ROOT);
        if ("SUCCESS".equals(current)) {
            return;
        }
        boolean samePayment = Objects.equals(order.getDownPaymentPaymentNo(), result.getPaymentNo());
        if (!samePayment && !"NOT_STARTED".equals(current)
            && !List.of("FAILED", "EXPIRED").contains(current)) {
            log.warn("首付结果不属于当前支付尝试,orderNo={},paymentNo={}", result.getOrderNo(), result.getPaymentNo());
            return;
        }
        if (!List.of("NOT_STARTED", "WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING", "SUCCESS", "FAILED", "EXPIRED")
            .contains(incoming)) {
            incoming = "UNKNOWN";
        }
        if (samePayment && List.of("FAILED", "EXPIRED").contains(current)
            && List.of("WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING").contains(incoming)) {
            log.warn("终态后的迟到中间态已忽略,orderNo={},status={}", result.getOrderNo(), incoming);
            return;
        }
        if ("SUCCESS".equals(incoming)) {
            java.math.BigDecimal fee = result.getFeeAmount() == null ? java.math.BigDecimal.ZERO : result.getFeeAmount();
            java.math.BigDecimal tax = result.getTaxAmount() == null ? java.math.BigDecimal.ZERO : result.getTaxAmount();
            java.math.BigDecimal expectedReceived = result.getAmount() == null ? null
                : result.getAmount().add(fee).add(tax);
            if (!"INSTALLMENT".equals(order.getPayType())
                || order.getDownPayment() == null || result.getAmount() == null
                || order.getDownPayment().compareTo(result.getAmount()) != 0
                || !Objects.equals(order.getCurrency(), result.getCurrency())
                || fee.signum() < 0 || tax.signum() < 0
                || result.getReceivedAmount() != null && expectedReceived != null
                && result.getReceivedAmount().compareTo(expectedReceived) != 0) {
                log.warn("首付金额/币种/订单一归属不一致,不推进订单,orderNo={}", result.getOrderNo());
                return;
            }
            orderMapper.update(null,
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
                    .set(MallOrder::getDownPaymentStatus, "SUCCESS")
                    .set(MallOrder::getDownPaymentPaymentNo, result.getPaymentNo())
                    .set(MallOrder::getDownPaymentChannel, result.getChannel())
                    .set(MallOrder::getDownPaymentPaidTime, result.getPaidTime() == null
                        ? MallTime.now() : result.getPaidTime())
                    .set(MallOrder::getDownPaymentReceiptAmount, result.getReceivedAmount() == null
                        ? result.getAmount() : result.getReceivedAmount())
                    .eq(MallOrder::getOrderId, order.getOrderId())
                    .ne(MallOrder::getDownPaymentStatus, "SUCCESS"));
            return;
        }
        if (List.of("WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING", "FAILED", "EXPIRED").contains(incoming)) {
            orderMapper.update(null,
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
                    .set(MallOrder::getDownPaymentStatus, incoming)
                    .set(MallOrder::getDownPaymentPaymentNo, result.getPaymentNo())
                    .set(MallOrder::getDownPaymentChannel, result.getChannel())
                    .eq(MallOrder::getOrderId, order.getOrderId())
                    .ne(MallOrder::getDownPaymentStatus, "SUCCESS"));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reconcileDownPayment(MallOrder order) {
        if (order == null || StringUtils.isBlank(order.getOrderNo())
            || "SUCCESS".equals(order.getDownPaymentStatus())) {
            return;
        }
        List<RemoteInstallmentPaymentVo> payments;
        try {
            payments = mallCreditService.listInstallmentPayments(order.getOrderNo(), order.getUserId(), "DOWN_PAYMENT");
        } catch (RuntimeException exception) {
            log.warn("查询信贷首付支付状态失败,orderNo={}: {}", order.getOrderNo(), exception.getMessage());
            return;
        }
        if (payments == null) {
            return;
        }
        payments.stream()
            .filter(item -> item != null && "SUCCESS".equals(item.getStatus()))
            .findFirst()
            .ifPresent(payment -> applyDownPaymentResult(toDownPaymentResult(order.getOrderNo(), payment)));
    }

    private RemoteInstallmentDownPaymentResultBo toDownPaymentResult(String orderNo,
                                                                     RemoteInstallmentPaymentVo payment) {
        RemoteInstallmentDownPaymentResultBo result = new RemoteInstallmentDownPaymentResultBo();
        result.setOrderNo(orderNo);
        result.setPaymentNo(payment.getPaymentNo());
        result.setBusinessRequestNo(payment.getBusinessRequestNo());
        result.setResult(payment.getStatus());
        result.setFinalFlag(payment.getFinalFlag());
        result.setAmount(payment.getAmount());
        result.setCurrency(payment.getCurrency());
        result.setReceivedAmount(payment.getReceivedAmount());
        result.setFeeAmount(payment.getFeeAmount());
        result.setTaxAmount(payment.getTaxAmount());
        result.setChannel(payment.getChannel());
        result.setChannelTradeNo(payment.getChannelTradeNo());
        result.setReferenceNo(payment.getReferenceNo());
        result.setPayUrl(payment.getPayUrl());
        result.setPaymentInstruction(payment.getPaymentInstruction());
        result.setValidUntil(payment.getValidUntil());
        result.setPaidTime(payment.getFinalTime());
        result.setMessage(StringUtils.blankToDefault(payment.getFailureMessage(), payment.getFailureCode()));
        return result;
    }

    private static final Set<String> SETTLED_LOAN_STATUSES = Set.of("SETTLED", "EARLY_SETTLED");

    @Override
    public void applyLoanSettled(RemoteInstallmentLoanSettledBo result) {
        if (result == null || StringUtils.isBlank(result.getOrderNo()) || StringUtils.isBlank(result.getBillNo())) {
            log.warn("借据结清回写缺少订单号或借据号");
            return;
        }
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, result.getOrderNo()).one();
        if (order == null) {
            log.warn("借据结清回写未找到订单,orderNo={}", result.getOrderNo());
            return;
        }
        applyLoanSettled(order, result.getBillNo(), result.getSettledTime());
    }

    @Override
    public boolean reconcileSettlement(MallOrder order) {
        if (order == null || !isInstallment(order)
            || !OrderStatusEnum.REPAYING.getCode().equals(order.getStatus())
            || StringUtils.isBlank(order.getOrderNo()) || StringUtils.isBlank(order.getBillNo())
            || order.getUserId() == null) {
            return false;
        }
        try {
            RemoteRepayPlanVo plan = mallCreditService.getInstallmentRepaymentPlan(
                order.getOrderNo(), order.getUserId());
            if (plan == null || !SETTLED_LOAN_STATUSES.contains(
                StringUtils.blankToDefault(plan.getLoanStatus(), "").toUpperCase(java.util.Locale.ROOT))) {
                return false;
            }
            if (StringUtils.isNotBlank(plan.getBillNo()) && !Objects.equals(plan.getBillNo(), order.getBillNo())) {
                log.error("结清对账借据不一致,orderNo={},current={},remote={}",
                    order.getOrderNo(), order.getBillNo(), plan.getBillNo());
                return false;
            }
            return applyLoanSettled(order, order.getBillNo(), null);
        } catch (RuntimeException exception) {
            log.warn("分期结清主动对账失败,orderNo={},error={}", order.getOrderNo(), exception.getMessage());
            return false;
        }
    }

    @Override
    public boolean syncVersionedCreditApproval(MallOrder order, RemoteCreditGrantStateVo state) {
        if (order == null || state == null || !Boolean.TRUE.equals(state.getContractEffective())
            || StringUtils.isBlank(state.getContractNo())) {
            return false;
        }
        boolean advance = OrderStatusEnum.PENDING_CREDIT.getCode().equals(order.getStatus());
        boolean contractChanged = !Objects.equals(order.getCreditContractNo(), state.getContractNo());
        boolean applyChanged = StringUtils.isNotBlank(state.getApplyNo())
            && !Objects.equals(order.getCreditApplyNo(), state.getApplyNo());
        if (!advance && !contractChanged && !applyChanged) {
            return false;
        }
        var update = com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
            .eq(MallOrder::getOrderId, order.getOrderId());
        if (contractChanged) {
            update.set(MallOrder::getCreditContractNo, state.getContractNo());
        }
        if (applyChanged) {
            update.set(MallOrder::getCreditApplyNo, state.getApplyNo());
        }
        if (advance) {
            update.set(MallOrder::getStatus, OrderStatusEnum.CREDIT_APPROVED.getCode())
                .eq(MallOrder::getStatus, OrderStatusEnum.PENDING_CREDIT.getCode());
        }
        int updated = orderMapper.update(null, update);
        if (updated != 1) {
            if (advance) {
                MallOrder current = orderMapper.selectById(order.getOrderId());
                if (current != null && OrderStatusEnum.CREDIT_APPROVED.getCode().equals(current.getStatus())) {
                    order.setStatus(current.getStatus());
                    order.setCreditContractNo(current.getCreditContractNo());
                    order.setCreditApplyNo(current.getCreditApplyNo());
                }
            }
            return false;
        }
        if (contractChanged) {
            order.setCreditContractNo(state.getContractNo());
        }
        if (applyChanged) {
            order.setCreditApplyNo(state.getApplyNo());
        }
        if (advance) {
            order.setStatus(OrderStatusEnum.CREDIT_APPROVED.getCode());
        }
        return true;
    }

    private boolean applyLoanSettled(MallOrder order, String billNo, LocalDateTime settledTime) {
        if (order == null || StringUtils.isBlank(billNo)) {
            return false;
        }
        if (OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus())) {
            if (StringUtils.isNotBlank(order.getBillNo()) && !Objects.equals(order.getBillNo(), billNo)) {
                log.error("已完成订单收到不同借据结清回写,orderNo={},current={},incoming={}",
                    order.getOrderNo(), order.getBillNo(), billNo);
            }
            return false;
        }
        if (!OrderStatusEnum.REPAYING.getCode().equals(order.getStatus())) {
            log.warn("非还款中订单忽略借据结清回写,orderNo={},status={},billNo={}",
                order.getOrderNo(), order.getStatus(), billNo);
            return false;
        }
        if (StringUtils.isBlank(order.getBillNo()) || !Objects.equals(order.getBillNo(), billNo)) {
            log.error("借据结清回写与订单借据不一致,orderNo={},current={},incoming={}",
                order.getOrderNo(), order.getBillNo(), billNo);
            return false;
        }
        LocalDateTime now = MallTime.now();
        LocalDateTime finishTime = settledTime == null ? now : settledTime;
        int updated = orderMapper.update(null,
            com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
                .set(MallOrder::getStatus, OrderStatusEnum.COMPLETED.getCode())
                .set(MallOrder::getFinishTime, finishTime)
                .eq(MallOrder::getOrderId, order.getOrderId())
                .eq(MallOrder::getStatus, OrderStatusEnum.REPAYING.getCode())
                .eq(MallOrder::getBillNo, billNo));
        if (updated == 0) {
            log.warn("订单结清状态并发未更新,orderNo={},billNo={}", order.getOrderNo(), billNo);
            return false;
        }
        order.setStatus(OrderStatusEnum.COMPLETED.getCode());
        order.setFinishTime(finishTime);
        return true;
    }

    void reconcileSettlementsOnRead(List<MallOrderVo> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        for (MallOrderVo record : records) {
            reconcileSettlementOnRead(record);
        }
    }

    private void reconcileSettlementOnRead(MallOrderVo vo) {
        if (vo == null || !"INSTALLMENT".equals(vo.getPayType())
            || !OrderStatusEnum.REPAYING.getCode().equals(vo.getStatus())
            || StringUtils.isBlank(vo.getBillNo()) || vo.getUserId() == null) {
            return;
        }
        MallOrder candidate = new MallOrder();
        candidate.setOrderId(vo.getOrderId());
        candidate.setOrderNo(vo.getOrderNo());
        candidate.setUserId(vo.getUserId());
        candidate.setPayType(vo.getPayType());
        candidate.setStatus(vo.getStatus());
        candidate.setBillNo(vo.getBillNo());
        if (reconcileSettlement(candidate)) {
            vo.setStatus(candidate.getStatus());
            vo.setFinishTime(candidate.getFinishTime());
        }
    }

    @Override
    public Boolean reconcileLoan(Long orderId) {
        MallOrder order = requireOrder(orderId);
        if (OrderStatusEnum.REPAYING.getCode().equals(order.getStatus())) {
            reconcileSettlement(order);
            return true;
        }
        if (OrderStatusEnum.LOAN_REJECTED.getCode().equals(order.getStatus())) {
            return true;
        }
        if (!OrderStatusEnum.DISBURSING.getCode().equals(order.getStatus())
            || StringUtils.isBlank(order.getLoanRequestId())) {
            throw new ServiceException("当前订单状态不允许对账");
        }
        try {
            RemoteLoanApplyVo result = mallCreditService.queryInstallmentLoan(order);
            if (result != null && ("NOT_FOUND".equals(result.getStatus())
                || "ACCEPTED".equals(result.getStatus())
                && "TO_DISBURSE".equals(result.getBizStatus())
                || "ACCEPTED".equals(result.getStatus())
                && "APPLYING".equals(result.getBizStatus())
                && ("FAIL".equals(result.getProcessStatus()) || "PENDING".equals(result.getProcessStatus())))) {
                result = mallCreditService.applyInstallmentLoan(order);
            }
            if (result != null && !"NOT_FOUND".equals(result.getStatus())) {
                applyLoanResult(order.getOrderNo(), order.getLoanRequestId(), result.getStatus(),
                    result.getBillNo(), result.getMessage());
                if (order.getPurchaseProcessId() != null && purchaseProcessLifecycleService != null) {
                    purchaseProcessLifecycleService.recompute(order.getOrderId(), "LOAN_RECONCILE",
                        order.getLoanRequestId());
                }
            }
            return true;
        } catch (RuntimeException exception) {
            log.warn("分期用信主动对账失败,orderNo={},loanRequestId={},error={}",
                order.getOrderNo(), order.getLoanRequestId(), exception.getMessage());
            return false;
        }
    }

    @Override
    public int reconcileLoans(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        LambdaQueryWrapper<MallOrder> query = QueryBuilder.lambda(MallOrder.class)
            .in(true, MallOrder::getStatus, OrderStatusEnum.DISBURSING.getCode(),
                OrderStatusEnum.REPAYING.getCode())
            .orderByAsc(MallOrder::getOrderId)
            .build();
        query.last("limit " + limit);
        int count = 0;
        for (MallOrder order : orderMapper.selectList(query)) {
            try {
                if (Boolean.TRUE.equals(reconcileLoan(order.getOrderId()))) {
                    count++;
                }
            } catch (RuntimeException exception) {
                log.warn("单笔分期用信对账失败,orderId={},error={}", order.getOrderId(), exception.getMessage());
            }
        }
        return count;
    }

    /**
     * 后台取消订单
     *
     * @param orderId      订单ID
     * @param cancelReason 取消原因
     * @return 是否处理成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean cancel(Long orderId, String cancelReason) {
        return doCancel(orderId, CANCEL_BY_ADMIN, cancelReason);
    }

    /**
     * 客户取消本人的订单,不是本人的订单按不存在处理
     *
     * @param orderId 订单ID
     * @return 是否处理成功
     */
    @Transactional(rollbackFor = Exception.class)
    public Boolean cancelByCustomer(Long orderId) {
        MallOrder order = orderMapper.selectById(orderId);
        if (order == null || !LoginHelper.getUserId().equals(order.getUserId())) {
            throw new ServiceException("订单不存在");
        }
        return doCancel(orderId, CANCEL_BY_CUSTOMER, null);
    }

    private Boolean doCancel(Long orderId, String cancelBy, String cancelReason) {
        MallOrder order = requireOrder(orderId);
        if (order.getPurchaseProcessId() != null) {
            throw new ServiceException("流程订单请使用销售流程取消入口");
        }
        if (OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            registerCreditCancel(order);
            return true;
        }
        if (hasBlockingCollection(order)) {
            throw new ServiceException("订单存在处理中或已成功收款，不能直接取消");
        }
        List<String> cancellableStatuses = List.of(
            OrderStatusEnum.UNPAID.getCode(),
            OrderStatusEnum.PENDING_CREDIT.getCode(),
            OrderStatusEnum.CREDIT_REJECTED.getCode(),
            OrderStatusEnum.CREDIT_APPROVED.getCode());
        String creditCancelRequestId = "INSTALLMENT".equals(order.getPayType())
            ? StringUtils.blankToDefault(order.getCreditCancelRequestId(), "CR" + order.getOrderNo()) : null;
        int updated = orderMapper.update(null,
            com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
                .set(MallOrder::getStatus, OrderStatusEnum.CANCELLED.getCode())
                .set(MallOrder::getCancelTime, MallTime.now())
                .set(MallOrder::getCancelBy, cancelBy)
                .set(StringUtils.isNotBlank(cancelReason), MallOrder::getCancelReason, cancelReason)
                .set(creditCancelRequestId != null, MallOrder::getCreditCancelRequestId, creditCancelRequestId)
                .set(creditCancelRequestId != null, MallOrder::getCreditCancelStatus, "PENDING")
                .eq(MallOrder::getOrderId, orderId)
                .in(MallOrder::getStatus, cancellableStatuses));
        if (updated == 0) {
            MallOrder current = requireOrder(orderId);
            if (OrderStatusEnum.CANCELLED.getCode().equals(current.getStatus())) {
                registerCreditCancel(current);
                return true;
            }
            throw new ServiceException("当前订单状态不允许取消,状态:" + current.getStatus());
        }
        order.setStatus(OrderStatusEnum.CANCELLED.getCode());
        order.setCancelBy(cancelBy);
        order.setCancelTime(MallTime.now());
        if (StringUtils.isNotBlank(cancelReason)) {
            order.setCancelReason(cancelReason);
        }
        order.setCreditCancelRequestId(creditCancelRequestId);
        if (creditCancelRequestId != null) {
            order.setCreditCancelStatus("PENDING");
        }
        restoreStock(orderId);
        registerCreditCancel(order);
        return true;
    }

    private boolean hasBlockingCollection(MallOrder order) {
        if (collectionOrderMapper == null || !"FULL".equals(order.getPayType())) {
            return false;
        }
        return collectionOrderMapper.lambda()
            .eq(com.folypay.mall.purchase.domain.MallCollectionOrder::getOrderId, order.getOrderId())
            .in(com.folypay.mall.purchase.domain.MallCollectionOrder::getStatus,
                List.of("WAIT_CONFIRM", "CREATED", "WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING", "SUCCESS"))
            .count() > 0;
    }

    private void registerCreditCancel(MallOrder order) {
        if (!"INSTALLMENT".equals(order.getPayType()) || !"PENDING".equals(order.getCreditCancelStatus())) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatchCreditCancel(order);
                }
            });
        } else {
            dispatchCreditCancel(order);
        }
    }

    private boolean dispatchCreditCancel(MallOrder order) {
        try {
            RemoteCreditActionVo result = mallCreditService.cancelInstallmentCredit(order);
            String nextStatus = result != null && "SUCCESS".equals(result.getStatus()) ? "SUCCESS"
                : result != null && "REJECTED".equals(result.getStatus()) ? "REJECTED" : "PENDING";
            if (!"PENDING".equals(nextStatus)) {
                markCreditCancelStatus(order, nextStatus);
            }
            if ("SUCCESS".equals(nextStatus) && purchaseProcessLifecycleService != null) {
                purchaseProcessLifecycleService.resumeAfterClosedAttempt(order.getOrderId());
            }
            return "SUCCESS".equals(nextStatus);
        } catch (RuntimeException exception) {
            log.warn("信贷取消关闭结果未知,等待补偿,orderNo={},cancelRequestId={}",
                order.getOrderNo(), order.getCreditCancelRequestId());
            return false;
        }
    }

    private void markCreditCancelStatus(MallOrder order, String status) {
        orderMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
            .set(MallOrder::getCreditCancelStatus, status)
            .eq(MallOrder::getOrderId, order.getOrderId())
            .eq(MallOrder::getCreditCancelRequestId, order.getCreditCancelRequestId()));
        order.setCreditCancelStatus(status);
    }

    @Override
    public int reconcileCreditCancellations(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        LambdaQueryWrapper<MallOrder> query = QueryBuilder.lambda(MallOrder.class)
            .eq(true, MallOrder::getStatus, OrderStatusEnum.CANCELLED.getCode())
            .eq(true, MallOrder::getCreditCancelStatus, "PENDING")
            .orderByAsc(MallOrder::getOrderId)
            .build();
        query.last("limit " + limit);
        int count = 0;
        for (MallOrder order : orderMapper.selectList(query)) {
            try {
                if (dispatchCreditCancel(order)) {
                    count++;
                }
            } catch (RuntimeException exception) {
                log.warn("单笔信贷取消补偿失败,orderId={},error={}", order.getOrderId(), exception.getMessage());
            }
        }
        return count;
    }

    /**
     * 完成现金订单前的状态校验:只有待付款订单可以处理
     */
    private MallOrder requireUnpaid(Long orderId) {
        MallOrder order = requireOrder(orderId);
        if (!OrderStatusEnum.UNPAID.getCode().equals(order.getStatus())) {
            throw new ServiceException("当前订单状态不允许该操作,状态:" + order.getStatus());
        }
        return order;
    }

    private boolean isInstallment(MallOrder order) {
        return "INSTALLMENT".equals(order.getPayType());
    }

    private MallOrder requireOrder(Long orderId) {
        MallOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new ServiceException("订单不存在");
        }
        return order;
    }

    /**
     * 扣减商品库存,库存不足时不扣减并返回 false
     *
     * @param goodsId  商品ID
     * @param quantity 购买数量
     * @return 是否扣减成功
     */
    public boolean deductStock(Long goodsId, int quantity) {
        return goodsMapper.lambda()
            .setDecrBy(true, MallGoods::getStockQuantity, quantity)
            .eq(MallGoods::getGoodsId, goodsId)
            .ge(MallGoods::getStockQuantity, quantity)
            .update();
    }

    /**
     * 把订单占用的商品库存加回
     *
     * @param orderId 订单ID
     */
    public void restoreStock(Long orderId) {
        List<MallOrderItem> items = orderItemMapper.selectList(QueryBuilder.lambda(MallOrderItem.class)
            .eq(true, MallOrderItem::getOrderId, orderId)
            .build());
        for (MallOrderItem item : items) {
            goodsMapper.lambda()
                .setIncrBy(true, MallGoods::getStockQuantity, item.getQuantity())
                .eq(MallGoods::getGoodsId, item.getGoodsId())
                .update();
        }
    }

    /**
     * 为订单列表批量填充明细
     */
    void fillItems(List<MallOrderVo> orders) {
        if (orders == null || orders.isEmpty()) {
            return;
        }
        List<Long> orderIds = orders.stream().map(MallOrderVo::getOrderId).toList();
        Map<Long, List<MallOrderItemVo>> itemMap = orderItemMapper.selectVoList(
                QueryBuilder.lambda(MallOrderItem.class).in(true, MallOrderItem::getOrderId, orderIds).build()).stream()
            .collect(Collectors.groupingBy(MallOrderItemVo::getOrderId));
        orders.forEach(order -> order.setItems(itemMap.getOrDefault(order.getOrderId(), List.of())));
    }

}
