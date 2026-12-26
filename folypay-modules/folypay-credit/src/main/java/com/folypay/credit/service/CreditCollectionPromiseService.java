package com.folypay.credit.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.core.CreditRiskEventFactory;
import com.folypay.credit.domain.CreditCollectionCase;
import com.folypay.credit.domain.CreditCollectionPromise;
import com.folypay.credit.mapper.CreditCollectionCaseMapper;
import com.folypay.credit.mapper.CreditCollectionPromiseMapper;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 催收还款承诺生命周期：创建、到期校验、兑现、违约与取消，并产生可关联风险事件。
 */
@RequiredArgsConstructor
@Service
public class CreditCollectionPromiseService {

    private final CreditCollectionPromiseMapper promiseMapper;
    private final CreditCollectionCaseMapper caseMapper;
    private final ICreditOutboxEventService outboxEventService;

    /** 创建待跟踪承诺，案件进入已承诺状态并提升跟进优先级。 */
    @Transactional(rollbackFor = Exception.class)
    public CreditCollectionPromise createPromise(Long caseId, Long loanContractId, Long customerId,
                                                 LocalDate promiseDate, BigDecimal promiseAmount,
                                                 String contactChannel, String collectorId) {
        if (caseId == null || loanContractId == null || customerId == null) {
            throw new ServiceException("承诺还款缺少案件、借据或客户ID");
        }
        if (promiseDate == null) {
            throw new ServiceException("承诺还款日期不能为空");
        }
        if (promiseDate.isBefore(LocalDate.now())) {
            throw new ServiceException("承诺还款日期不能早于今天");
        }
        if (promiseAmount == null || promiseAmount.signum() <= 0) {
            throw new ServiceException("承诺还款金额必须大于0");
        }
        CreditCollectionCase collectionCase = caseMapper.selectById(caseId);
        if (collectionCase == null) {
            throw new ServiceException("承诺还款关联催收案件不存在: " + caseId);
        }
        if ("CLOSED".equals(collectionCase.getCaseStatus())) {
            throw new ServiceException("已结案案件不能登记承诺还款");
        }
        long id = IdWorker.getId();
        CreditCollectionPromise promise = new CreditCollectionPromise();
        promise.setPromiseId(id);
        promise.setPromiseNo("PR-" + id);
        promise.setCaseId(caseId);
        promise.setLoanContractId(loanContractId);
        promise.setCustomerId(customerId);
        promise.setPromiseDate(promiseDate);
        promise.setPromiseAmount(promiseAmount);
        promise.setCurrency("MXN");
        promise.setContactChannel(StringUtils.blankToDefault(contactChannel, ""));
        promise.setPromiseStatus("ACTIVE");
        promise.setCollectorId(StringUtils.blankToDefault(collectorId, ""));
        promise.setRemark("");
        promise.setDelFlag("0");
        if (promiseMapper.insert(promise) <= 0) {
            throw new ServiceException("承诺还款保存失败");
        }
        int priority = (collectionCase.getPriority() == null ? 0 : collectionCase.getPriority()) + 5;
        collectionCase.setPriority(priority);
        collectionCase.setCaseStatus("PROMISED");
        if (collectionCase.getNextFollowTime() == null) {
            collectionCase.setNextFollowTime(promiseDate.atTime(9, 0));
        }
        caseMapper.updateById(collectionCase);
        return promise;
    }

    /** 到期校验：超过承诺日仍未兑现的承诺标记违约，提升案件优先级并产生破诺事件。 */
    @Transactional(rollbackFor = Exception.class)
    public List<CreditCollectionPromise> evaluateDuePromises(LocalDate today) {
        LocalDate checkDate = today == null ? LocalDate.now() : today;
        List<CreditCollectionPromise> due = promiseMapper.selectDueActive(checkDate);
        if (due == null || due.isEmpty()) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now();
        List<CreditCollectionPromise> broken = new ArrayList<>();
        for (CreditCollectionPromise promise : due) {
            if (!"ACTIVE".equals(promise.getPromiseStatus())) {
                continue;
            }
            markBroken(promise, now);
            broken.add(promise);
        }
        return broken;
    }

    /** 承诺兑现：验证足额还款后标记已兑现并产生正面还款行为事件。 */
    @Transactional(rollbackFor = Exception.class)
    public CreditCollectionPromise markKept(Long promiseId, BigDecimal repaidAmount, LocalDateTime paidTime) {
        CreditCollectionPromise promise = promiseId == null ? null : promiseMapper.selectById(promiseId);
        if (promise == null) {
            throw new ServiceException("承诺还款记录不存在: " + promiseId);
        }
        if ("KEPT".equals(promise.getPromiseStatus())) {
            return promise;
        }
        if (!"ACTIVE".equals(promise.getPromiseStatus())) {
            throw new ServiceException("仅履约中的承诺可以标记兑现");
        }
        return markKeptInternal(promise, repaidAmount, paidTime == null ? LocalDateTime.now() : paidTime);
    }

    /** 还款核销事件自动匹配同借据未到期承诺并兑现。 */
    @Transactional(rollbackFor = Exception.class)
    public List<CreditCollectionPromise> applyRepaymentVerified(RemoteRiskEventBo event) {
        if (event == null || event.getLoanContractId() == null || event.getContextSnapshot() == null) {
            return List.of();
        }
        BigDecimal repaid = decimalValue(event.getContextSnapshot().get("verifiedAmount"));
        if (repaid == null || repaid.signum() <= 0) {
            return List.of();
        }
        LocalDateTime paidTime = event.getOccurredAt() == null ? LocalDateTime.now() : event.getOccurredAt();
        LocalDate paidDate = paidTime.toLocalDate();
        List<CreditCollectionPromise> active = promiseMapper.selectActiveByLoanContract(event.getLoanContractId());
        if (active == null || active.isEmpty()) {
            return List.of();
        }
        BigDecimal remaining = repaid;
        List<CreditCollectionPromise> kept = new ArrayList<>();
        for (CreditCollectionPromise promise : active) {
            if (!"ACTIVE".equals(promise.getPromiseStatus()) || promise.getPromiseDate() == null) {
                continue;
            }
            if (paidDate.isAfter(promise.getPromiseDate())) {
                continue;
            }
            BigDecimal required = promise.getPromiseAmount() == null ? BigDecimal.ZERO : promise.getPromiseAmount();
            if (required.signum() <= 0 || remaining.compareTo(required) < 0) {
                continue;
            }
            markKeptInternal(promise, remaining, paidTime);
            remaining = remaining.subtract(required);
            kept.add(promise);
            if (remaining.signum() <= 0) {
                break;
            }
        }
        return kept;
    }

    /** 取消尚未兑现的承诺，不计入违约或守约。 */
    @Transactional(rollbackFor = Exception.class)
    public CreditCollectionPromise cancel(Long promiseId, String operator, String reason) {
        CreditCollectionPromise promise = promiseId == null ? null : promiseMapper.selectById(promiseId);
        if (promise == null) {
            throw new ServiceException("承诺还款记录不存在: " + promiseId);
        }
        if (!"ACTIVE".equals(promise.getPromiseStatus())) {
            throw new ServiceException("仅履约中的承诺可以取消");
        }
        promise.setPromiseStatus("CANCELLED");
        promise.setRemark(appendRemark(promise.getRemark(), "cancelledBy=" + StringUtils.blankToDefault(operator, "")
            + ";reason=" + StringUtils.blankToDefault(reason, "")));
        if (promiseMapper.updateById(promise) <= 0) {
            throw new ServiceException("承诺还款取消保存失败");
        }
        CreditCollectionCase collectionCase = caseMapper.selectById(promise.getCaseId());
        if (collectionCase != null && "PROMISED".equals(collectionCase.getCaseStatus())) {
            collectionCase.setCaseStatus("IN_PROGRESS");
            caseMapper.updateById(collectionCase);
        }
        return promise;
    }

    /** 查询案件的承诺历史。 */
    public List<CreditCollectionPromise> listByCaseId(Long caseId) {
        List<CreditCollectionPromise> promises = promiseMapper.selectByCaseId(caseId);
        return promises == null ? List.of() : promises;
    }

    private CreditCollectionPromise markKeptInternal(CreditCollectionPromise promise, BigDecimal repaidAmount,
                                                     LocalDateTime paidTime) {
        BigDecimal amount = repaidAmount == null ? BigDecimal.ZERO : repaidAmount;
        BigDecimal required = promise.getPromiseAmount() == null ? BigDecimal.ZERO : promise.getPromiseAmount();
        if (amount.compareTo(required) < 0) {
            throw new ServiceException("还款金额未足额覆盖承诺金额");
        }
        promise.setPromiseStatus("KEPT");
        promise.setKeptTime(paidTime);
        if (promiseMapper.updateById(promise) <= 0) {
            throw new ServiceException("承诺兑现状态保存失败");
        }
        CreditCollectionCase collectionCase = caseMapper.selectById(promise.getCaseId());
        if (collectionCase != null && !"CLOSED".equals(collectionCase.getCaseStatus())) {
            int oldPriority = collectionCase.getPriority() == null ? 0 : collectionCase.getPriority();
            collectionCase.setPriority(Math.max(0, oldPriority - 5));
            if ("PROMISED".equals(collectionCase.getCaseStatus())) {
                collectionCase.setCaseStatus("IN_PROGRESS");
            }
            collectionCase.setRemark(appendRemark(collectionCase.getRemark(), "promiseKept=" + promise.getPromiseNo()));
            caseMapper.updateById(collectionCase);
        }
        outboxEventService.enqueuePostloanEvent(CreditRiskEventFactory.promiseKept(
            promise, collectionCase, amount, paidTime));
        return promise;
    }

    private void markBroken(CreditCollectionPromise promise, LocalDateTime now) {
        promise.setPromiseStatus("BROKEN");
        promise.setBrokenTime(now);
        promise.setRemark(appendRemark(promise.getRemark(), "promiseBrokenAt=" + now));
        if (promiseMapper.updateById(promise) <= 0) {
            throw new ServiceException("承诺违约状态保存失败");
        }
        CreditCollectionCase collectionCase = caseMapper.selectById(promise.getCaseId());
        if (collectionCase != null && !"CLOSED".equals(collectionCase.getCaseStatus())) {
            int oldPriority = collectionCase.getPriority() == null ? 0 : collectionCase.getPriority();
            collectionCase.setPriority(oldPriority + 20);
            collectionCase.setCaseStatus("IN_PROGRESS");
            collectionCase.setNextFollowTime(now.plusDays(1));
            collectionCase.setRemark(appendRemark(collectionCase.getRemark(),
                "promiseBroken=" + promise.getPromiseNo()));
            caseMapper.updateById(collectionCase);
        }
        outboxEventService.enqueuePostloanEvent(CreditRiskEventFactory.promiseBroken(promise, collectionCase));
    }

    private BigDecimal decimalValue(Object value) {
        if (value == null || StringUtils.isBlank(value.toString())) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        try {
            return new BigDecimal(value.toString().trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String appendRemark(String current, String addition) {
        String base = StringUtils.blankToDefault(current, "");
        String joined = base.isEmpty() ? addition : base + ";" + addition;
        return joined.length() <= 500 ? joined : joined.substring(0, 500);
    }
}
