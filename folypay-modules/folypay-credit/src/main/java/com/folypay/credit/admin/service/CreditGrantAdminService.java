package com.folypay.credit.admin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.admin.domain.CreditAdminReview;
import com.folypay.credit.admin.domain.bo.CreditGrantCommandBo;
import com.folypay.credit.admin.domain.bo.CreditReviewDecisionBo;
import com.folypay.credit.admin.domain.vo.CreditAdminReviewVo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.domain.vo.CreditGrantAdminDetailVo;
import com.folypay.credit.domain.ApproveLog;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditApprovedOffer;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.domain.vo.ApproveLogVo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.mapper.ApproveLogMapper;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditApprovedOfferMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.service.CreditOfferLifecycle;
import com.folypay.credit.service.ICreditApplyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 授信运营查询、人工审批与人工推翻双人复核边界，复用原授信领域事务和风险最终结论校验。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreditGrantAdminService {

    private static final String OVERRIDE_COMMAND = "GRANT_MANUAL_OVERRIDE";

    private final CreditApplyMapper applyMapper;
    private final CreditContractMapper contractMapper;
    private final CreditLineMapper lineMapper;
    private final ApproveLogMapper approveLogMapper;
    private final ICreditApplyService creditApplyService;
    private final CreditAdminCommandExecutor commandExecutor;
    private final CreditAdminReviewService reviewService;
    private final CreditRemoteSummaryService remoteSummaryService;
    private final JsonMapper jsonMapper;

    @Autowired(required = false)
    private CreditApplyVersionMapper creditApplyVersionMapper;

    @Autowired(required = false)
    private CreditApprovedOfferMapper creditApprovedOfferMapper;

    @Autowired(required = false)
    private CreditProductMapper creditProductMapper;

    @Autowired(required = false)
    private CreditOfferLifecycle offerLifecycle;

    public PageResult<CreditApplyVo> page(CreditApplyBo bo, PageQuery pageQuery) {
        Map<String, Object> params = bo.getParams();
        Page<CreditApplyVo> page = applyMapper.selectAdminPage(pageQuery.build(),
            QueryBuilder.lambda(CreditApply.class)
                .eqIfText(CreditApply::getApplyNo, bo.getApplyNo())
                .eqIfText(CreditApply::getPartnerReqNo, bo.getPartnerReqNo())
                .eqIfText(CreditApply::getMallOrderNo, bo.getMallOrderNo())
                .eqIfPresent(CreditApply::getCustomerId, bo.getCustomerId())
                .eqIfPresent(CreditApply::getProductId, bo.getProductId())
                .eqIfText(CreditApply::getProcessStatus, bo.getProcessStatus())
                .eqIfText(CreditApply::getBizStatus, bo.getBizStatus())
                .eqIfText(CreditApply::getRiskResult, bo.getRiskResult())
                .eqIfText(CreditApply::getRiskFinalFlag, bo.getRiskFinalFlag())
                .betweenParams(CreditApply::getCreateTime, params, "beginTime", "endTime")
                .orderByDesc(CreditApply::getApplyId)
                .build());
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    public CreditGrantAdminDetailVo detail(Long applyId) {
        CreditApplyVo apply = requiredApply(applyId);
        CreditGrantAdminDetailVo vo = new CreditGrantAdminDetailVo();
        vo.setApply(apply);
        vo.setApplyVersion(versionOf(apply));
        fillCurrentOffer(vo, applyId);
        List<CreditContract> contracts = contractMapper.selectList(Wrappers.<CreditContract>lambdaQuery()
            .eq(CreditContract::getApplyId, applyId)
            .orderByDesc(CreditContract::getContractId)
            .last("limit 1"));
        if (!contracts.isEmpty()) {
            CreditContract contract = contracts.getFirst();
            vo.setContract(contractMapper.selectVoById(contract.getContractId()));
            List<CreditLine> lines = lineMapper.selectList(Wrappers.<CreditLine>lambdaQuery()
                .eq(CreditLine::getCreditContractId, contract.getContractId())
                .orderByDesc(CreditLine::getLineId)
                .last("limit 1"));
            if (!lines.isEmpty()) {
                vo.setLine(lineMapper.selectVoById(lines.getFirst().getLineId()));
            }
        }
        List<ApproveLogVo> approvals = approveLogMapper.selectVoList(Wrappers.<ApproveLog>lambdaQuery()
            .eq(ApproveLog::getBizType, "CREDIT")
            .and(wrapper -> wrapper.eq(ApproveLog::getBizId, applyId).or().eq(ApproveLog::getBizNo, apply.getApplyNo()))
            .orderByAsc(ApproveLog::getLogId));
        vo.setApprovals(approvals);
        vo.setRiskSummary(remoteSummaryService.riskSummary("CREDIT", riskRequestIdOf(applyId, apply.getApplyNo())));
        vo.setMallSummary(remoteSummaryService.mallSummary(apply.getMallOrderNo()));
        vo.setReviews(reviewService.listByBusiness(OVERRIDE_COMMAND, applyId));
        return vo;
    }

    /** 管理读模型只投影当前方案的绝对时效，不改写已经发生且真实的风控结果。 */
    private void fillCurrentOffer(CreditGrantAdminDetailVo vo, Long applyId) {
        if (creditApprovedOfferMapper == null || offerLifecycle == null) {
            return;
        }
        CreditApprovedOffer offer = creditApprovedOfferMapper.lambda()
            .eq(CreditApprovedOffer::getApplyId, applyId)
            .ne(CreditApprovedOffer::getStatus, "REPLACED")
            .orderByDesc(CreditApprovedOffer::getOfferVersion, CreditApprovedOffer::getOfferId)
            .last("limit 1").one();
        Instant now = offerLifecycle.now();
        vo.setServerTime(offerLifecycle.serverTime(now));
        if (offer == null) {
            return;
        }
        String status = offerLifecycle.effectiveStatus(offer, now);
        vo.setCurrentOfferStatus(status);
        vo.setCurrentOfferVersion(offer.getOfferVersion());
        vo.setCurrentOfferDeadline(offerLifecycle.currentDeadline(offer));
        boolean productValid = true;
        if (creditProductMapper != null) {
            CreditProduct product = creditProductMapper.selectById(offer.getProductId());
            productValid = product != null && (product.getExpireDate() == null || product.getExpireDate()
                .atZone(java.time.ZoneId.systemDefault()).toInstant().isAfter(now));
        }
        vo.setCurrentOfferCanRenew(offerLifecycle.canRenew(offer, now) && productValid);
    }

    private String riskRequestIdOf(Long applyId, String applyNo) {
        if (creditApplyVersionMapper != null) {
            try {
                CreditApplyVersion version = creditApplyVersionMapper.selectLatestByApplyId(applyId);
                if (version != null && StringUtils.isNotBlank(version.getRiskRequestId())) {
                    return version.getRiskRequestId();
                }
            } catch (RuntimeException exception) {
                log.debug("解析版本化授信风险请求号失败,applyId={}", applyId, exception);
            }
        }
        return applyNo;
    }

    public CreditCommandReceiptVo approve(Long applyId, CreditGrantCommandBo bo, String actorId) {
        return decide(applyId, "GRANT_APPROVE", bo, actorId, true);
    }

    public CreditCommandReceiptVo reject(Long applyId, CreditGrantCommandBo bo, String actorId) {
        if (StringUtils.isBlank(opinionOf(bo))) {
            throw new ServiceException("拒绝原因/审批意见不能为空");
        }
        return decide(applyId, "GRANT_REJECT", bo, actorId, false);
    }

    /**
     * 发起人工推翻风险建议的双人复核。申请阶段只创建复核单，不执行审批、不生成合同或额度。
     */
    public CreditAdminReviewVo requestOverride(Long applyId, CreditGrantCommandBo bo, String actorId) {
        if (StringUtils.isBlank(bo.getAdjustReason())) {
            throw new ServiceException("人工调整风险建议值必须填写调整原因");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        putIfPresent(payload, "approveAmount", bo.getApproveAmount());
        putIfPresent(payload, "approveTerm", bo.getApproveTerm());
        putIfPresent(payload, "approveRate", bo.getApproveRate());
        payload.put("adjustReason", bo.getAdjustReason().trim());
        payload.put("opinion", opinionOf(bo));
        String reason = StringUtils.blankToDefault(bo.getReason(), bo.getAdjustReason());
        return reviewService.request(bo.getRequestId(), OVERRIDE_COMMAND, applyId, actorId,
            payload, bo.getExpectedVersion(), reason, () -> {
                CreditApplyVo apply = requiredVersion(applyId, bo.getExpectedVersion());
                if (!GrantBizStatusEnum.APPLYING.getCode().equals(apply.getBizStatus())) {
                    throw new ServiceException("当前申请状态不允许人工审批");
                }
                if (!isDifferent(apply, bo)) {
                    throw new ServiceException("未调整风险建议值，无需发起人工推翻复核");
                }
            });
    }

    public CreditAdminReviewVo decideOverride(Long reviewId, CreditReviewDecisionBo bo, String reviewerId) {
        return reviewService.decide(reviewId, bo.getRequestId(), Boolean.TRUE.equals(bo.getApproved()),
            bo.getNote(), reviewerId, OVERRIDE_COMMAND, review -> executeApprovedOverride(review, reviewerId));
    }

    private CreditCommandReceiptVo decide(Long applyId, String commandType, CreditGrantCommandBo bo,
                                          String actorId, boolean approve) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("expectedVersion", bo.getExpectedVersion());
        payload.put("opinion", opinionOf(bo));
        payload.put("approveAmount", bo.getApproveAmount());
        payload.put("approveTerm", bo.getApproveTerm());
        payload.put("approveRate", bo.getApproveRate());
        return commandExecutor.execute(bo.getRequestId(), commandType, applyId, actorId, payload, () -> {
            CreditApplyVo latest = requiredVersion(applyId, bo.getExpectedVersion());
            if (isDifferent(latest, bo)) {
                throw new ServiceException("调整风险建议额度/期限/利率须通过人工推翻双人复核入口");
            }
            CreditApplyBo command = new CreditApplyBo();
            command.setApplyId(applyId);
            command.setApprover(actorId);
            command.setApproveOpinion(opinionOf(bo));
            if (approve) {
                if (latest.getRiskSuggestAmount() != null) command.setApproveAmount(latest.getRiskSuggestAmount());
                if (latest.getRiskSuggestTerm() != null) command.setApproveTerm(latest.getRiskSuggestTerm());
                if (latest.getRiskSuggestRate() != null) command.setApproveRate(latest.getRiskSuggestRate());
                creditApplyService.approve(command);
            } else {
                creditApplyService.reject(command);
            }
            return state(requiredApply(applyId), commandType);
        });
    }

    @SuppressWarnings("unchecked")
    private Object executeApprovedOverride(CreditAdminReview review, String reviewerId) {
        Map<String, Object> payload;
        try {
            payload = jsonMapper.readValue(review.getPayloadJson(), Map.class);
        } catch (RuntimeException exception) {
            throw new ServiceException("人工推翻复核参数损坏，无法执行");
        }
        requiredVersion(review.getBusinessId(), review.getExpectedVersion());
        CreditApplyBo command = new CreditApplyBo();
        command.setApplyId(review.getBusinessId());
        command.setApprover(reviewerId);
        command.setApproveOpinion((String) payload.get("opinion"));
        command.setApproveAmount(decimal(payload.get("approveAmount")));
        command.setApproveTerm(integer(payload.get("approveTerm")));
        command.setApproveRate(decimal(payload.get("approveRate")));
        command.setAdjustReason((String) payload.get("adjustReason"));
        creditApplyService.approve(command);
        return state(requiredApply(review.getBusinessId()), "GRANT_MANUAL_OVERRIDE");
    }

    private CreditApplyVo requiredApply(Long applyId) {
        CreditApplyVo apply = applyId == null ? null : applyMapper.selectAdminById(applyId);
        if (apply == null) {
            throw new ServiceException("授信申请不存在或无权访问");
        }
        return apply;
    }

    private CreditApplyVo requiredVersion(Long applyId, String expectedVersion) {
        CreditApplyVo apply = requiredApply(applyId);
        if (expectedVersion == null || !versionOf(apply).equals(expectedVersion.trim())) {
            throw new ServiceException("授信申请版本已变化，请刷新后重试");
        }
        return apply;
    }

    private Map<String, Object> state(CreditApplyVo apply, String action) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("applyId", apply.getApplyId());
        result.put("action", action);
        result.put("processStatus", apply.getProcessStatus());
        result.put("bizStatus", apply.getBizStatus());
        result.put("applyVersion", versionOf(apply));
        result.put("approveAmount", apply.getApproveAmount());
        result.put("approveTerm", apply.getApproveTerm());
        result.put("approveRate", apply.getApproveRate());
        return result;
    }

    private void rejectAdjustedTermsInNormalApprove(Long applyId, CreditGrantCommandBo bo) {
        CreditApplyVo apply = requiredApply(applyId);
        if (isDifferent(apply, bo)) {
            throw new ServiceException("调整风险建议额度/期限/利率须通过人工推翻双人复核入口");
        }
    }

    private static String versionOf(CreditApplyVo apply) {
        return apply.getUpdateTime() == null ? "" : apply.getUpdateTime().toString();
    }

    private static String opinionOf(CreditGrantCommandBo bo) {
        return StringUtils.blankToDefault(bo.getOpinion(), bo.getReason());
    }

    private static boolean isDifferent(CreditApplyVo apply, CreditGrantCommandBo bo) {
        if (bo == null) {
            return false;
        }
        return (bo.getApproveAmount() != null && (apply.getRiskSuggestAmount() == null
            || bo.getApproveAmount().compareTo(apply.getRiskSuggestAmount()) != 0))
            || (bo.getApproveTerm() != null && !Objects.equals(bo.getApproveTerm(), apply.getRiskSuggestTerm()))
            || (bo.getApproveRate() != null && (apply.getRiskSuggestRate() == null
            || bo.getApproveRate().compareTo(apply.getRiskSuggestRate()) != 0));
    }

    private static void putIfPresent(Map<String, Object> payload, String key, Object value) {
        if (value != null) {
            payload.put(key, value instanceof BigDecimal decimal ? decimal.toPlainString() : value);
        }
    }

    private static BigDecimal decimal(Object value) {
        return value == null ? null : new BigDecimal(String.valueOf(value));
    }

    private static Integer integer(Object value) {
        if (value == null) {
            return null;
        }
        return value instanceof Number number ? number.intValue() : Integer.valueOf(String.valueOf(value));
    }
}
