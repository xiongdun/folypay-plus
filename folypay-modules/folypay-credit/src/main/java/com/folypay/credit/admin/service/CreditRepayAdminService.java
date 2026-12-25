package com.folypay.credit.admin.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.admin.domain.bo.CreditAdminCommandBo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.domain.vo.CreditRepayAdminDetailVo;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepayRecord;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.domain.bo.RepayApplyBo;
import com.folypay.credit.domain.bo.RepayRecordBo;
import com.folypay.credit.domain.bo.RepayScheduleBo;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.domain.vo.RepayApplyVo;
import com.folypay.credit.domain.vo.RepayRecordVo;
import com.folypay.credit.domain.vo.RepayScheduleVo;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.IRepayApplyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 还款运营查询与受控命令。手动核销只复用原事务，不修改金额或强制平账。
 */
@Service
@RequiredArgsConstructor
public class CreditRepayAdminService {

    private final RepayApplyMapper applyMapper;
    private final RepayScheduleMapper scheduleMapper;
    private final RepayRecordMapper recordMapper;
    private final LoanContractMapper loanContractMapper;
    private final CreditPaymentOrderMapper paymentOrderMapper;
    private final IRepayApplyService repayApplyService;
    private final CreditAdminCommandExecutor commandExecutor;

    public PageResult<RepayScheduleVo> schedulePage(RepayScheduleBo bo, PageQuery pageQuery) {
        Map<String, Object> params = bo.getParams();
        Page<RepayScheduleVo> page = scheduleMapper.selectAdminPage(pageQuery.build(),
            QueryBuilder.lambda(RepaySchedule.class)
                .eqIfPresent(RepaySchedule::getLoanContractId, bo.getLoanContractId())
                .eqIfPresent(RepaySchedule::getCreditContractId, bo.getCreditContractId())
                .eqIfText(RepaySchedule::getBizStatus, bo.getBizStatus())
                .eqIfPresent(RepaySchedule::getPeriod, bo.getPeriod())
                .betweenParams(RepaySchedule::getDueDate, params, "beginDueDate", "endDueDate")
                .orderByAsc(RepaySchedule::getDueDate)
                .orderByAsc(RepaySchedule::getScheduleId)
                .build());
        page.getRecords().forEach(this::enrichOverdueDays);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    public PageResult<RepayScheduleVo> overduePage(RepayScheduleBo bo, PageQuery pageQuery) {
        bo.setBizStatus("OVERDUE");
        return schedulePage(bo, pageQuery);
    }

    public PageResult<RepayApplyVo> applyPage(RepayApplyBo bo, PageQuery pageQuery) {
        Map<String, Object> params = bo.getParams();
        Page<RepayApplyVo> page = applyMapper.selectAdminPage(pageQuery.build(),
            QueryBuilder.lambda(RepayApply.class)
                .eqIfText(RepayApply::getApplyNo, bo.getApplyNo())
                .eqIfText(RepayApply::getPartnerReqNo, bo.getPartnerReqNo())
                .eqIfPresent(RepayApply::getLoanContractId, bo.getLoanContractId())
                .eqIfPresent(RepayApply::getCreditContractId, bo.getCreditContractId())
                .eqIfPresent(RepayApply::getCustomerId, bo.getCustomerId())
                .eqIfText(RepayApply::getProcessStatus, bo.getProcessStatus())
                .eqIfText(RepayApply::getBizStatus, bo.getBizStatus())
                .betweenParams(RepayApply::getCreateTime, params, "beginTime", "endTime")
                .orderByDesc(RepayApply::getRepayApplyId)
                .build());
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * 渠道已成功但本地尚未核销的申请视图；该筛选只读，不将扣款成功误当成已还。
     */
    public PageResult<RepayApplyVo> pendingPostingPage(RepayApplyBo bo, PageQuery pageQuery) {
        bo.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        bo.setBizStatus("TO_VERIFY");
        return applyPage(bo, pageQuery);
    }

    public PageResult<RepayRecordVo> recordPage(RepayRecordBo bo, PageQuery pageQuery) {
        Map<String, Object> params = bo.getParams();
        Page<RepayRecordVo> page = recordMapper.selectAdminPage(pageQuery.build(),
            QueryBuilder.lambda(RepayRecord.class)
                .eqIfPresent(RepayRecord::getRepayApplyId, bo.getRepayApplyId())
                .eqIfPresent(RepayRecord::getLoanContractId, bo.getLoanContractId())
                .eqIfPresent(RepayRecord::getCreditContractId, bo.getCreditContractId())
                .eqIfPresent(RepayRecord::getCustomerId, bo.getCustomerId())
                .eqIfText(RepayRecord::getPayChannel, bo.getPayChannel())
                .eqIfText(RepayRecord::getTransNo, bo.getTransNo())
                .betweenParams(RepayRecord::getRepayTime, params, "beginTime", "endTime")
                .orderByDesc(RepayRecord::getRecordId)
                .build());
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    public CreditRepayAdminDetailVo detail(Long repayApplyId) {
        RepayApplyVo apply = requiredApply(repayApplyId);
        CreditRepayAdminDetailVo vo = new CreditRepayAdminDetailVo();
        vo.setApply(apply);
        vo.setApplyVersion(versionOf(apply));
        vo.setLoanContract(apply.getLoanContractId() == null ? null
            : loanContractMapper.selectVoById(apply.getLoanContractId()));
        List<RepayScheduleVo> schedules = scheduleMapper.selectVoList(
            QueryBuilder.lambda(RepaySchedule.class)
                .eq(RepaySchedule::getLoanContractId, apply.getLoanContractId())
                .orderByAsc(RepaySchedule::getPeriod).build());
        schedules.forEach(this::enrichOverdueDays);
        vo.setSchedules(schedules);
        List<CreditPaymentOrderVo> payments = paymentOrderMapper.selectVoList(
            QueryBuilder.lambda(CreditPaymentOrder.class)
                .and(wrapper -> wrapper.eq(CreditPaymentOrder::getRepayApplyId, repayApplyId)
                    .or().eq(CreditPaymentOrder::getBusinessNo, apply.getApplyNo()))
                .orderByDesc(CreditPaymentOrder::getPaymentOrderId).build());
        vo.setPaymentOrders(payments);
        vo.setRecords(recordMapper.selectVoList(QueryBuilder.lambda(RepayRecord.class)
            .eq(RepayRecord::getRepayApplyId, repayApplyId)
            .orderByAsc(RepayRecord::getRecordId).build()));
        return vo;
    }

    /**
     * 手动触发已扣款成功申请的核销；重复 requestId 或既有核销事实不会生成重复流水。
     */
    public CreditCommandReceiptVo verify(Long repayApplyId, CreditAdminCommandBo bo, String actorId) {
        if (bo.getReason() == null || bo.getReason().isBlank()) {
            throw new ServiceException("核销原因不能为空");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("expectedVersion", bo.getExpectedVersion());
        payload.put("reason", bo.getReason());
        return commandExecutor.execute(bo.getRequestId(), "REPAY_VERIFY", repayApplyId, actorId, payload, () -> {
            requiredVersion(repayApplyId, bo.getExpectedVersion());
            repayApplyService.verify(repayApplyId);
            return state(requiredApply(repayApplyId), "REPAY_VERIFY");
        });
    }

    /**
     * 还款扣款只调用统一支付应用服务，由稳定申请号/支付请求号恢复原交易，不直接标记成功。
     */
    public Map<String, Object> deduct(Long repayApplyId, CreditAdminCommandBo bo, String actorId) {
        if (bo.getReason() == null || bo.getReason().isBlank()) {
            throw new ServiceException("扣款指令原因不能为空");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("expectedVersion", bo.getExpectedVersion());
        payload.put("reason", bo.getReason());
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) commandExecutor.executeResult(bo.getRequestId(),
            "REPAY_DEDUCT", repayApplyId, actorId, payload, () -> {
                requiredVersion(repayApplyId, bo.getExpectedVersion());
                repayApplyService.deduct(repayApplyId);
                Map<String, Object> current = state(requiredApply(repayApplyId), "REPAY_DEDUCT");
                current.put("triggeredBy", actorId);
                current.put("requestId", bo.getRequestId());
                return current;
            });
        return new LinkedHashMap<>(result);
    }

    /**
     * 仅作废未形成有效扣款或成功支付交易的申请；不影响还款计划、额度和既有支付交易。
     */
    public CreditCommandReceiptVo cancel(Long repayApplyId, CreditAdminCommandBo bo, String actorId) {
        if (bo.getReason() == null || bo.getReason().isBlank()) {
            throw new ServiceException("作废原因不能为空");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("expectedVersion", bo.getExpectedVersion());
        payload.put("reason", bo.getReason());
        return commandExecutor.execute(bo.getRequestId(), "REPAY_CANCEL", repayApplyId, actorId, payload, () -> {
            requiredVersion(repayApplyId, bo.getExpectedVersion());
            repayApplyService.cancel(repayApplyId, actorId, bo.getReason());
            return state(requiredApply(repayApplyId), "REPAY_CANCEL");
        });
    }

    private RepayApplyVo requiredApply(Long repayApplyId) {
        RepayApplyVo apply = repayApplyId == null ? null : applyMapper.selectAdminById(repayApplyId);
        if (apply == null) {
            throw new ServiceException("还款申请不存在或无权访问");
        }
        return apply;
    }

    private RepayApplyVo requiredVersion(Long repayApplyId, String expectedVersion) {
        RepayApplyVo apply = requiredApply(repayApplyId);
        if (expectedVersion == null || !versionOf(apply).equals(expectedVersion.trim())) {
            throw new ServiceException("还款申请版本已变化，请刷新后重试");
        }
        return apply;
    }

    private Map<String, Object> state(RepayApplyVo apply, String action) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repayApplyId", apply.getRepayApplyId());
        result.put("action", action);
        result.put("processStatus", apply.getProcessStatus());
        result.put("bizStatus", apply.getBizStatus());
        result.put("applyVersion", versionOf(apply));
        return result;
    }

    private void enrichOverdueDays(RepayScheduleVo schedule) {
        if (schedule.getDueDate() == null || "PAID".equals(schedule.getBizStatus())) {
            schedule.setOverdueDays(0L);
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        long days = schedule.getDueDate().isBefore(now)
            ? Math.max(0L, Duration.between(schedule.getDueDate(), now).toDays()) : 0L;
        schedule.setOverdueDays(days);
    }

    private static String versionOf(RepayApplyVo apply) {
        return apply.getUpdateTime() == null ? "" : apply.getUpdateTime().toString();
    }
}
