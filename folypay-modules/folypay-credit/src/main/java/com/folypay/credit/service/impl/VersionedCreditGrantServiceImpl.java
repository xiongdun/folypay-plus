package com.folypay.credit.service.impl;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditCancelBo;
import com.folypay.credit.api.domain.RemoteCreditDraftCreateBo;
import com.folypay.credit.api.domain.RemoteCreditDraftSaveBo;
import com.folypay.credit.api.domain.RemoteCreditDraftVo;
import com.folypay.credit.api.domain.RemoteCreditFormalSubmitBo;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.credit.api.domain.RemoteCreditOfferConfirmBo;
import com.folypay.credit.api.domain.RemoteCreditOfferSignBo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentBo;
import com.folypay.credit.api.domain.RemoteInstallmentPlanVo;
import com.folypay.credit.api.domain.RemoteRepayScheduleVo;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.ConsentInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.core.InstallmentProductResolver;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RepayPlanResult;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.core.RiskSuggestionValidator;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditApprovedOffer;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditCustomerConsent;
import com.folypay.credit.domain.CreditInstallmentCommand;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.CustomerInfo;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.enums.ConsentMethodEnum;
import com.folypay.credit.enums.CreditContractStatusEnum;
import com.folypay.credit.enums.CreditLineStatusEnum;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditApprovedOfferMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.mapper.CreditInstallmentCommandMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditConsentService;
import com.folypay.credit.service.ICreditIntakeService;
import com.folypay.credit.service.ICustomerInfoService;
import com.folypay.credit.service.IIdentityVerificationService;
import com.folypay.credit.service.IVersionedCreditGrantService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 版本化授信申请、核准方案、客户确认、签署生效与额度激活。
 *
 * <p>旧申请不写版本表，继续走原进件/方案/签署实现；新路径必须经过冻结版本、
 * 版本化核准方案和客户本人命令，不能由旧入口绕过。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VersionedCreditGrantServiceImpl implements IVersionedCreditGrantService {

    public static final String DRAFT = "DRAFT";
    public static final String FROZEN = "FROZEN";
    public static final String OFFERED = "OFFERED";
    public static final String REJECTED = "REJECTED";
    public static final String BLOCKED = "BLOCKED";
    public static final String SUPERSEDED = "SUPERSEDED";
    public static final String CONFIRMED = "CONFIRMED";
    public static final String SIGNED = "SIGNED";
    public static final String OFFER_ACTIVE = "ACTIVE";
    public static final String OFFER_CONFIRMED = "CONFIRMED";
    public static final String OFFER_SIGNED = "SIGNED";
    public static final String OFFER_REPLACED = "REPLACED";
    public static final String OFFER_EXPIRED = "EXPIRED";
    public static final String OFFER_CANCELLED = "CANCELLED";
    public static final String CUSTOMER_ACTOR = "CUSTOMER";
    public static final String OFFER_CONFIRM_COMMAND = "OFFER_CONFIRM_V2";
    public static final String OFFER_SIGN_COMMAND = "OFFER_SIGN_V2";
    private static final long OFFER_VALID_MINUTES = 30L;

    private final CreditApplyMapper applyMapper;
    private final CreditApplyVersionMapper versionMapper;
    private final CreditApprovedOfferMapper offerMapper;
    private final CreditContractMapper contractMapper;
    private final CreditLineMapper lineMapper;
    private final CreditProductMapper productMapper;
    private final InstallmentProductResolver installmentProductResolver;
    private final CreditInstallmentCommandMapper commandMapper;
    private final CreditCustomerConsentMapper consentMapper;
    private final ICreditConsentService consentService;
    private final CreditOutboxEventMapper outboxMapper;
    private final CreditPaymentOrderMapper paymentOrderMapper;
    private final ICustomerInfoService customerInfoService;
    private final ICreditIntakeService intakeService;
    private final IIdentityVerificationService identityService;
    private final CreditIdentityProperties identityProperties;
    private final RiskSuggestionValidator suggestionValidator;
    private final RepayPlanEngine repayPlanEngine;
    private final RiskDecisionRequestFactory requestFactory;
    private final RiskService riskService;
    private final ObjectProvider<CreditRiskDecisionService> riskDecisionProvider;
    private final IBizStatusLogService bizStatusLogService;
    private final JsonMapper jsonMapper;

    @Override
    public boolean handles(Long applyId) {
        return applyId != null && versionMapper.selectCount(
            Wrappers.<CreditApplyVersion>lambdaQuery().eq(CreditApplyVersion::getApplyId, applyId)) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteCreditVersionVo createDraft(RemoteCreditDraftCreateBo request) {
        validateDraftCreate(request);
        normalizeApplication(request.getApplication(), request.getMallOrderNo());
        ApplyInfo applyInfo = request.getApplication().getApplyInfo();
        CreditApplyVersion duplicate = versionMapper.lambda()
            .eq(CreditApplyVersion::getRequestId, request.getRequestId()).one();
        if (duplicate != null) {
            CreditApply existingApply = requireOwnedApplyById(duplicate.getApplyId(), request.getCustomerUserId(),
                request.getMallOrderNo());
            applyInfo.setProductId(existingApply.getProductId());
            String duplicatePayloadJson = json(request.getApplication());
            if (!Objects.equals(duplicate.getPayloadHash(), sha256(duplicatePayloadJson))) {
                throw new ServiceException("相同草稿请求号不能提交不同内容");
            }
            return toVersionVo(existingApply, duplicate, true);
        }
        CreditApply existing = applyMapper.lambda()
            .eq(CreditApply::getVersionedBusinessKey, request.getMallOrderNo()).one();
        if (existing != null) {
            throw new ServiceException("该商城订单已存在版本化授信申请，请继续原申请或保存新草稿");
        }
        CreditProduct product = installmentProductResolver.resolve(applyInfo.getCurrency(),
            applyInfo.getApplyAmount(), applyInfo.getApplyTerm());
        applyInfo.setProductId(product.getProductId());
        String payloadJson = json(request.getApplication());
        String payloadHash = sha256(payloadJson);
        CustomerInfo customer = customerInfoService.reuseOrCreate(request.getApplication().getCustomerInfo());
        LocalDateTime now = LocalDateTime.now();
        CreditApply apply = new CreditApply();
        Long applyId = IdWorker.getId();
        apply.setApplyId(applyId);
        apply.setApplyNo("CA" + applyId);
        apply.setCustomerId(customer.getCustomerId());
        apply.setMallUserId(request.getCustomerUserId());
        apply.setVersionedBusinessKey(request.getMallOrderNo());
        apply.setProductId(request.getApplication().getApplyInfo().getProductId());
        apply.setApplyAmount(request.getApplication().getApplyInfo().getApplyAmount());
        apply.setCurrency(request.getApplication().getApplyInfo().getCurrency());
        apply.setApplyTerm(request.getApplication().getApplyInfo().getApplyTerm());
        apply.setPurpose(request.getApplication().getApplyInfo().getPurpose());
        apply.setDownPayment(request.getApplication().getApplyInfo().getDownPayment());
        apply.setGoodsId(request.getApplication().getApplyInfo().getGoodsId());
        apply.setGoodsName(request.getApplication().getApplyInfo().getGoodsName());
        apply.setMallOrderNo(request.getMallOrderNo());
        apply.setApplyChannel(StringUtils.blankToDefault(request.getApplication().getHeader().getChannel(), "MALL"));
        apply.setPartnerReqNo(StringUtils.blankToDefault(request.getApplication().getHeader().getPartnerReqNo(),
            request.getMallOrderNo()));
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        apply.setCreateTime(now);
        applyMapper.insert(apply);
        intakeService.saveVersionedProfile(request.getApplication(), apply, false);

        CreditApplyVersion version = new CreditApplyVersion();
        Long versionId = IdWorker.getId();
        version.setVersionId(versionId);
        version.setApplyId(applyId);
        version.setVersionNo(1);
        version.setStatus(DRAFT);
        version.setRequestId(request.getRequestId());
        version.setRequestHash(draftHash(request.getRequestId(), request.getCustomerUserId(),
            request.getMallOrderNo(), payloadHash));
        version.setPayloadData(payloadJson);
        version.setPayloadHash(payloadHash);
        version.setCreateTime(now);
        versionMapper.insert(version);
        record(apply, null, ProcessStatusEnum.PENDING.getCode(), null, GrantBizStatusEnum.APPLYING.getCode(),
            "CREDIT_DRAFT_CREATE", "mall", request.getRequestId());
        return toVersionVo(apply, version, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteCreditVersionVo saveDraft(RemoteCreditDraftSaveBo request) {
        validateDraftSave(request);
        normalizeApplication(request.getApplication(), request.getMallOrderNo());
        CreditApply apply = requireOwnedApply(request.getCreditApplyNo(), request.getMallOrderNo(),
            request.getCustomerUserId());
        request.getApplication().getApplyInfo().setProductId(apply.getProductId());
        String payloadJson = json(request.getApplication());
        String payloadHash = sha256(payloadJson);
        CreditApplyVersion duplicate = versionMapper.lambda()
            .eq(CreditApplyVersion::getRequestId, request.getRequestId()).one();
        if (duplicate != null) {
            CreditApply existingApply = requireOwnedApplyById(duplicate.getApplyId(), request.getCustomerUserId(),
                request.getMallOrderNo());
            if (!Objects.equals(duplicate.getPayloadHash(), payloadHash)) {
                throw new ServiceException("相同草稿保存请求号不能提交不同内容");
            }
            return toVersionVo(existingApply, duplicate, true);
        }
        CreditApprovedOffer signedOffer = offerMapper.lambda().eq(CreditApprovedOffer::getApplyId, apply.getApplyId())
            .eq(CreditApprovedOffer::getStatus, OFFER_SIGNED).one();
        if (signedOffer != null) {
            throw new ServiceException("合同已生效，不能继续保存普通授信草稿");
        }
        validateCommercialTerms(apply, request.getApplication());
        syncDraftIdentityConsent(apply, request.getApplication());
        CreditApplyVersion latest = latestVersion(apply.getApplyId());
        if (latest != null && DRAFT.equals(latest.getStatus())) {
            supersedeDraft(latest);
        }
        int versionNo = latest == null ? 1 : latest.getVersionNo() + 1;
        // 草稿的完整内容以 credit_apply_version.payload_data 为准；规范化客户资料表只在正式提交时刷新，
        // 避免每次保存部分草稿都清空并重插全部地址、证件、联系人等子表，导致 Dubbo 消费端超时。
        CreditApplyVersion version = new CreditApplyVersion();
        Long versionId = IdWorker.getId();
        version.setVersionId(versionId);
        version.setApplyId(apply.getApplyId());
        version.setVersionNo(versionNo);
        version.setStatus(DRAFT);
        version.setRequestId(request.getRequestId());
        version.setRequestHash(draftHash(request.getRequestId(), request.getCustomerUserId(),
            request.getMallOrderNo(), payloadHash));
        version.setPayloadData(payloadJson);
        version.setPayloadHash(payloadHash);
        version.setCreateTime(LocalDateTime.now());
        versionMapper.insert(version);
        record(apply, null, apply.getProcessStatus(), null, apply.getBizStatus(),
            "CREDIT_DRAFT_SAVE", "mall", request.getRequestId());
        return toVersionVo(apply, version, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteCreditVersionVo submitVersion(RemoteCreditFormalSubmitBo request) {
        validateFormalSubmit(request);
        normalizeApplication(request.getApplication(), request.getMallOrderNo());
        CreditApply apply = requireOwnedApply(request.getCreditApplyNo(), request.getMallOrderNo(),
            request.getCustomerUserId());
        request.getApplication().getApplyInfo().setProductId(apply.getProductId());
        String payloadJson = json(request.getApplication());
        String payloadHash = sha256(payloadJson);
        String submitHash = formalHash(request, payloadHash);
        CreditApplyVersion duplicate = versionMapper.lambda()
            .eq(CreditApplyVersion::getFrozenRequestId, request.getRequestId()).one();
        if (duplicate != null) {
            CreditApply dupApply = requireOwnedApplyById(duplicate.getApplyId(), request.getCustomerUserId(),
                request.getMallOrderNo());
            if (!Objects.equals(dupApply.getApplyNo(), request.getCreditApplyNo())
                || !Objects.equals(duplicate.getVersionNo(), request.getVersion())
                || !Objects.equals(duplicate.getFrozenRequestHash(), submitHash)) {
                throw new ServiceException("相同正式提交请求号不能提交不同内容");
            }
            return toVersionVo(dupApply, duplicate, true);
        }
        CreditApplyVersion version = requireVersion(apply.getApplyId(), request.getVersion());
        if (!DRAFT.equals(version.getStatus())) {
            throw new ServiceException("当前版本不是可正式提交的草稿，状态:" + version.getStatus());
        }
        validateCommercialTerms(apply, request.getApplication());
        requireKyc(apply);
        requireSubmittedConsent(request.getApplication());
        CreditApprovedOffer signedOffer = offerMapper.lambda().eq(CreditApprovedOffer::getApplyId, apply.getApplyId())
            .eq(CreditApprovedOffer::getStatus, OFFER_SIGNED).one();
        if (signedOffer != null) {
            throw new ServiceException("已有签署生效合同，资料变更不能覆盖正式版本");
        }
        LocalDateTime now = LocalDateTime.now();
        int claimed = versionMapper.update(null, Wrappers.<CreditApplyVersion>lambdaUpdate()
            .set(CreditApplyVersion::getStatus, FROZEN)
            .set(CreditApplyVersion::getPayloadData, payloadJson)
            .set(CreditApplyVersion::getPayloadHash, payloadHash)
            .set(CreditApplyVersion::getFrozenRequestId, request.getRequestId())
            .set(CreditApplyVersion::getFrozenRequestHash, submitHash)
            .set(CreditApplyVersion::getFrozenAt, now)
            .set(CreditApplyVersion::getRiskRequestId, versionRiskRequestId(apply.getApplyNo(), version.getVersionNo()))
            .eq(CreditApplyVersion::getVersionId, version.getVersionId())
            .eq(CreditApplyVersion::getStatus, DRAFT));
        if (claimed != 1) {
            CreditApplyVersion submitted = versionMapper.lambda()
                .eq(CreditApplyVersion::getFrozenRequestId, request.getRequestId()).one();
            if (submitted != null && Objects.equals(submitted.getFrozenRequestHash(), submitHash)
                && Objects.equals(submitted.getVersionNo(), request.getVersion())) {
                return toVersionVo(applyMapper.selectById(submitted.getApplyId()), submitted, true);
            }
            throw new ServiceException("授信草稿版本已被并发提交或修改,请刷新");
        }
        version = versionMapper.selectById(version.getVersionId());
        supersedeOtherVersions(apply.getApplyId(), version.getVersionNo());
        intakeService.saveVersionedProfile(request.getApplication(), apply, true);
        requireKycAndConsent(apply);
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        apply.setRiskDecisionId(null);
        apply.setRiskProcessStatus(null);
        apply.setRiskResult(null);
        apply.setRiskFinalFlag("N");
        apply.setRiskReasonSummary(null);
        apply.setRiskScore(null);
        apply.setRiskSuggestAmount(null);
        apply.setRiskSuggestRate(null);
        apply.setRiskSuggestTerm(null);
        apply.setApproveAmount(null);
        apply.setApproveTerm(null);
        apply.setApproveRate(null);
        apply.setApproveTime(null);
        apply.setApprover(null);
        apply.setApproveOpinion(null);
        applyMapper.updateById(apply);

        RemoteRiskDecisionBo riskRequest = requestFactory.creditSnapshot(apply, request.getApplication());
        riskRequest.setRequestId(version.getRiskRequestId());
        riskRequest.getExtensions().put("applicationVersion", version.getVersionNo());
        String riskJson = jsonMapper.writer().with(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .writeValueAsString(riskRequest);
        CreditOutboxEvent outbox = new CreditOutboxEvent();
        outbox.setEventId("CREDIT:" + version.getRiskRequestId());
        outbox.setEventType(CreditOutboxEventServiceImpl.EVENT_TYPE);
        outbox.setAggregateType("CREDIT");
        outbox.setAggregateId(String.valueOf(apply.getApplyId()));
        outbox.setSceneCode("CREDIT");
        outbox.setRequestId(version.getRiskRequestId());
        outbox.setContextVersion(RiskDecisionRequestFactory.CREDIT_CONTEXT_VERSION);
        outbox.setPayloadData(riskJson);
        outbox.setPayloadHash(sha256(riskJson));
        outbox.setPublishStatus("PENDING");
        outbox.setRetryCount(0);
        outbox.setMaxRetryCount(20);
        outbox.setAvailableTime(now);
        outbox.setNextRetryTime(now);
        outbox.setVersion(0);
        outbox.setCreateTime(now);
        outboxMapper.insert(outbox);
        try {
            riskDecisionProvider.getObject().triggerAfterCommit(outbox.getOutboxId());
        } catch (RuntimeException exception) {
            log.warn("版本化授信提交后即时风控触发失败,由Outbox继续恢复,applyNo={},version={}",
                apply.getApplyNo(), version.getVersionNo(), exception);
        }
        record(apply, ProcessStatusEnum.PENDING.getCode(), ProcessStatusEnum.PENDING.getCode(),
            GrantBizStatusEnum.APPLYING.getCode(), GrantBizStatusEnum.APPLYING.getCode(),
            "CREDIT_VERSION_SUBMIT", "mall", request.getRequestId());
        return toVersionVo(apply, version, false);
    }

    @Override
    public RemoteCreditVersionVo getVersionByRequest(String requestId, Long customerUserId, String mallOrderNo) {
        if (StringUtils.isBlank(requestId) || customerUserId == null || StringUtils.isBlank(mallOrderNo)) {
            throw new ServiceException("版本查询请求号、客户和商城订单不能为空");
        }
        CreditApplyVersion version = versionMapper.lambda()
            .eq(CreditApplyVersion::getFrozenRequestId, requestId).one();
        if (version == null) {
            return null;
        }
        CreditApply apply = applyMapper.selectById(version.getApplyId());
        if (apply == null || !Objects.equals(apply.getMallUserId(), customerUserId)
            || !Objects.equals(apply.getMallOrderNo(), mallOrderNo)) {
            return null;
        }
        return toVersionVo(apply, version, false);
    }

    @Override
    public RemoteCreditDraftVo getLatestDraft(String mallOrderNo, Long customerUserId, String creditApplyNo) {
        if (StringUtils.isBlank(mallOrderNo) || customerUserId == null || StringUtils.isBlank(creditApplyNo)) {
            throw new ServiceException("授信草稿查询的订单、客户和申请不能为空");
        }
        CreditApply apply = requireOwnedApply(creditApplyNo, mallOrderNo, customerUserId);
        CreditApplyVersion latest = latestVersion(apply.getApplyId());
        if (latest == null || !DRAFT.equals(latest.getStatus()) || StringUtils.isBlank(latest.getPayloadData())) {
            return null;
        }
        RemoteCreditDraftVo draft = new RemoteCreditDraftVo();
        draft.setApplyNo(apply.getApplyNo());
        draft.setMallOrderNo(apply.getMallOrderNo());
        draft.setVersion(latest.getVersionNo());
        draft.setStatus(latest.getStatus());
        try {
            draft.setApplication(jsonMapper.readValue(latest.getPayloadData(), RemoteApplyMessage.class));
        } catch (RuntimeException exception) {
            throw new ServiceException("授信草稿内容无法读取，请重新保存草稿");
        }
        return draft;
    }

    @Override
    public RemoteCreditGrantStateVo getGrantState(String mallOrderNo, Long customerUserId) {
        if (StringUtils.isBlank(mallOrderNo) || customerUserId == null) {
            throw new ServiceException("授信状态查询的商城订单和客户不能为空");
        }
        CreditApply apply = applyMapper.lambda().eq(CreditApply::getMallOrderNo, mallOrderNo)
            .eq(CreditApply::getMallUserId, customerUserId).one();
        if (apply == null) {
            return null;
        }
        CreditApplyVersion latest = latestVersion(apply.getApplyId());
        CreditApprovedOffer offer = currentOffer(apply.getApplyId());
        RemoteCreditGrantStateVo state = new RemoteCreditGrantStateVo();
        state.setApplyId(apply.getApplyId());
        state.setApplyNo(apply.getApplyNo());
        state.setCustomerUserId(apply.getMallUserId());
        state.setCreditCustomerId(apply.getCustomerId());
        state.setMallOrderNo(apply.getMallOrderNo());
        if (latest != null) {
            state.setLatestVersion(latest.getVersionNo());
            state.setLatestVersionStatus(latest.getStatus());
            state.setRiskStatus(StringUtils.blankToDefault(latest.getRiskResult(), latest.getRiskProcessStatus()));
            state.setRiskResult(latest.getRiskResult());
            state.setRiskFinal("Y".equals(latest.getRiskFinalFlag()));
            state.setRiskProcessStatus(latest.getRiskProcessStatus());
            fillRiskReview(state, latest);
        }
        if (offer != null) {
            state.setOfferId(offer.getOfferId());
            state.setOfferStatus(effectiveOfferStatus(offer));
            state.setAccepted(offer.getAcceptedAt() != null);
            state.setAcceptedTime(offer.getAcceptedAt());
            state.setSigned(offer.getSignedAt() != null);
            state.setSignedTime(offer.getSignedAt());
            state.setPlan(toPlan(offer));
            if (offer.getVersionNo() != null) {
                state.setActiveVersion(offer.getVersionNo());
                state.setActiveVersionStatus(offer.getStatus());
            }
            state.setContractId(offer.getContractId());
            state.setContractVersion(offer.getContractVersion());
            CreditContract contract = offer.getContractId() == null ? null : contractMapper.selectById(offer.getContractId());
            if (contract != null) {
                state.setContractNo(contract.getContractNo());
                state.setContractStatus(contract.getBizStatus());
                state.setContractProcessStatus(contract.getProcessStatus());
                state.setContractEffective(CreditContractStatusEnum.EFFECTIVE.getCode().equals(contract.getBizStatus())
                    && "SIGNED".equals(contract.getProcessStatus()));
                CreditLine line = lineMapper.lambda()
                    .eq(CreditLine::getCreditContractId, contract.getContractId()).one();
                if (line != null) {
                    state.setLineId(line.getLineId());
                    state.setLineStatus(line.getBizStatus());
                    state.setLineTotalAmount(line.getTotalAmount());
                    state.setLineAvailableAmount(line.getAvailableAmount());
                }
            }
        }
        state.setNextStep(resolveNextStep(apply, latest, offer, state));
        state.setRequiredConsentType(identityProperties.getRequiredConsentType());
        return state;
    }

    /** 仅对人工复审/补件状态补充只读复审信息，查询失败不阻塞授信状态返回。 */
    private void fillRiskReview(RemoteCreditGrantStateVo state, CreditApplyVersion version) {
        if (version.getRiskDecisionId() == null || StringUtils.isBlank(version.getRiskRequestId())
            || !("MANUAL".equals(version.getRiskResult()) || "SUPPLEMENT".equals(version.getRiskResult()))) {
            return;
        }
        try {
            RiskResult decision = riskService.getDecision("CREDIT", version.getRiskRequestId());
            if (decision == null || !Objects.equals(decision.getDecisionId(), version.getRiskDecisionId())) {
                return;
            }
            state.setReviewStatus(decision.getReviewStatus());
            state.setSupplementItems(decision.getSupplementItems() == null
                ? new ArrayList<>() : new ArrayList<>(decision.getSupplementItems()));
            state.setSupplementDeadline(decision.getSupplementDeadline());
            state.setDueTime(decision.getDueTime());
        } catch (RuntimeException exception) {
            log.warn("查询授信风控复审信息失败,applyNo={},version={}: {}", state.getApplyNo(),
                version.getVersionNo(), exception.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteCreditActionVo confirmOffer(RemoteCreditOfferConfirmBo request) {
        validateConfirm(request);
        CreditApply apply = requireOwnedApply(request.getCreditApplyNo(), request.getMallOrderNo(),
            request.getCustomerUserId());
        CreditApprovedOffer offer = requireOffer(request.getOfferId(), apply.getApplyId(),
            request.getOfferVersion());
        String hash = confirmHash(request);
        CreditInstallmentCommand existing = commandMapper.lambda()
            .eq(CreditInstallmentCommand::getRequestId, request.getRequestId()).one();
        if (existing != null) {
            requireCommand(existing, OFFER_CONFIRM_COMMAND, hash, apply.getApplyId());
            return receipt(existing, "OFFER_CONFIRM");
        }
        requireCustomerActor(request.getActorType());
        if (OFFER_REPLACED.equals(offer.getStatus())) {
            throw new ServiceException("该方案版本已被替换，不能确认");
        }
        if (isExpired(offer)) {
            throw new ServiceException("核准方案已过期，不能确认");
        }
        if (OFFER_SIGNED.equals(offer.getStatus()) || OFFER_CONFIRMED.equals(offer.getStatus())) {
            return existingSuccessReceipt(apply, offer, "OFFER_CONFIRM");
        }
        if (!OFFER_ACTIVE.equals(offer.getStatus())) {
            throw new ServiceException("当前方案状态不允许确认:" + offer.getStatus());
        }
        CreditApplyVersion version = requireVersion(apply.getApplyId(), offer.getVersionNo());
        if (!Objects.equals(version.getVersionId(), offer.getVersionId())
            || !OFFERED.equals(version.getStatus()) || !"Y".equals(version.getRiskFinalFlag())
            || !"PASS".equals(version.getRiskResult())) {
            throw new ServiceException("方案来源版本不是当前有效最终通过版本");
        }
        requireKycAndConsent(apply);
        LocalDateTime now = LocalDateTime.now();
        CreditInstallmentCommand command = newCommand(request.getRequestId(), OFFER_CONFIRM_COMMAND, apply, offer,
            hash, now);
        command.setPlanId(offer.getOfferNo());
        command.setPlanVersion(offer.getOfferVersion());
        command.setStatus("SUCCESS");
        try {
            commandMapper.insert(command);
        } catch (DuplicateKeyException exception) {
            CreditInstallmentCommand concurrent = commandMapper.lambda()
                .eq(CreditInstallmentCommand::getRequestId, request.getRequestId()).one();
            if (concurrent == null) {
                throw exception;
            }
            requireCommand(concurrent, OFFER_CONFIRM_COMMAND, hash, apply.getApplyId());
            return receipt(concurrent, "OFFER_CONFIRM");
        }
        int claimed = offerMapper.update(null, Wrappers.<CreditApprovedOffer>lambdaUpdate()
            .set(CreditApprovedOffer::getStatus, OFFER_CONFIRMED)
            .set(CreditApprovedOffer::getAcceptedRequestId, request.getRequestId())
            .set(CreditApprovedOffer::getAcceptedAt, now)
            .eq(CreditApprovedOffer::getOfferId, offer.getOfferId())
            .eq(CreditApprovedOffer::getStatus, OFFER_ACTIVE));
        if (claimed != 1) {
            CreditApprovedOffer current = offerMapper.selectById(offer.getOfferId());
            if (current != null && (OFFER_CONFIRMED.equals(current.getStatus())
                || OFFER_SIGNED.equals(current.getStatus()))) {
                return existingSuccessReceipt(apply, current, "OFFER_CONFIRM");
            }
            throw new ServiceException("方案确认发生并发状态变化,请刷新");
        }
        version.setStatus(CONFIRMED);
        versionMapper.updateById(version);
        apply.setBizStatus(GrantBizStatusEnum.PENDING_SIGN.getCode());
        applyMapper.updateById(apply);
        record(apply, ProcessStatusEnum.SUCCESS.getCode(), ProcessStatusEnum.SUCCESS.getCode(),
            GrantBizStatusEnum.APPROVED_PENDING.getCode(), GrantBizStatusEnum.PENDING_SIGN.getCode(),
            "OFFER_CONFIRM", "customer", request.getRequestId());
        return receipt(command, "OFFER_CONFIRM");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteCreditActionVo signOfferContract(RemoteCreditOfferSignBo request) {
        validateSign(request);
        CreditApply apply = requireOwnedApply(request.getCreditApplyNo(), request.getMallOrderNo(),
            request.getCustomerUserId());
        CreditApprovedOffer offer = requireOffer(request.getOfferId(), apply.getApplyId(),
            request.getOfferVersion());
        if (!Objects.equals(offer.getContractId(), request.getContractId())
            || !Objects.equals(offer.getContractVersion(), request.getContractVersion())) {
            throw new ServiceException("签署合同与当前方案版本不一致");
        }
        String hash = signHash(request);
        CreditInstallmentCommand existing = commandMapper.lambda()
            .eq(CreditInstallmentCommand::getRequestId, request.getRequestId()).one();
        if (existing != null) {
            requireCommand(existing, OFFER_SIGN_COMMAND, hash, apply.getApplyId());
            return receipt(existing, "OFFER_SIGN");
        }
        requireCustomerActor(request.getActorType());
        if (OFFER_SIGNED.equals(offer.getStatus()) || offer.getSignedAt() != null) {
            return existingSignedReceipt(apply, offer);
        }
        if (isExpired(offer)) {
            throw new ServiceException("核准方案已过期，不能签署");
        }
        if (!OFFER_CONFIRMED.equals(offer.getStatus()) || offer.getAcceptedAt() == null) {
            throw new ServiceException("必须先接受当前方案版本才能签署");
        }
        requireKycAndConsent(apply);
        CreditApplyVersion version = requireVersion(apply.getApplyId(), offer.getVersionNo());
        if (!CONFIRMED.equals(version.getStatus()) || !Objects.equals(version.getVersionId(), offer.getVersionId())) {
            throw new ServiceException("方案来源不是当前已确认版本");
        }
        CreditContract contract = request.getContractId() == null ? null
            : contractMapper.selectById(request.getContractId());
        if (contract == null || !Objects.equals(contract.getApplyId(), apply.getApplyId())
            || !Objects.equals(contract.getCustomerId(), apply.getCustomerId())
            || CreditContractStatusEnum.EFFECTIVE.getCode().equals(contract.getBizStatus())
            || "SIGNED".equals(contract.getProcessStatus())) {
            throw new ServiceException("合同不存在、归属不符或已生效");
        }
        LocalDateTime now = LocalDateTime.now();
        CreditProduct product = productMapper.selectById(apply.getProductId());
        LocalDateTime creditExpireDate = product != null ? product.getExpireDate() : contract.getExpireDate();
        CreditInstallmentCommand command = newCommand(request.getRequestId(), OFFER_SIGN_COMMAND, apply, offer,
            hash, now);
        command.setContractId(request.getContractId());
        command.setContractVersion(request.getContractVersion());
        command.setEvidenceResourceRef(request.getEvidenceResourceRef());
        command.setEvidenceSha256(request.getEvidenceSha256());
        command.setStatus("SUCCESS");
        try {
            commandMapper.insert(command);
        } catch (DuplicateKeyException exception) {
            CreditInstallmentCommand concurrent = commandMapper.lambda()
                .eq(CreditInstallmentCommand::getRequestId, request.getRequestId()).one();
            if (concurrent == null) {
                throw exception;
            }
            requireCommand(concurrent, OFFER_SIGN_COMMAND, hash, apply.getApplyId());
            return receipt(concurrent, "OFFER_SIGN");
        }
        int claimed = offerMapper.update(null, Wrappers.<CreditApprovedOffer>lambdaUpdate()
            .set(CreditApprovedOffer::getStatus, OFFER_SIGNED)
            .set(CreditApprovedOffer::getSignedRequestId, request.getRequestId())
            .set(CreditApprovedOffer::getSignedAt, now)
            .eq(CreditApprovedOffer::getOfferId, offer.getOfferId())
            .eq(CreditApprovedOffer::getStatus, OFFER_CONFIRMED));
        if (claimed != 1) {
            CreditApprovedOffer current = offerMapper.selectById(offer.getOfferId());
            if (current != null && OFFER_SIGNED.equals(current.getStatus())) {
                return existingSignedReceipt(apply, current);
            }
            throw new ServiceException("合同签署发生并发状态变化,请刷新");
        }
        int contractUpdated = contractMapper.update(null, Wrappers.<CreditContract>lambdaUpdate()
            .set(CreditContract::getSignDate, now)
            .set(CreditContract::getEffectiveDate, now)
            .set(CreditContract::getExpireDate, creditExpireDate)
            .set(CreditContract::getProcessStatus, "SIGNED")
            .set(CreditContract::getBizStatus, CreditContractStatusEnum.EFFECTIVE.getCode())
            .eq(CreditContract::getContractId, contract.getContractId())
            .ne(CreditContract::getBizStatus, CreditContractStatusEnum.EFFECTIVE.getCode()));
        if (contractUpdated != 1) {
            throw new ServiceException("合同生效状态更新失败,不能激活额度");
        }
        CreditLine line = lineMapper.lambda()
            .eq(CreditLine::getCreditContractId, contract.getContractId()).one();
        if (line == null) {
            line = new CreditLine();
            line.setLineId(IdWorker.getId());
            line.setCreditContractId(contract.getContractId());
            line.setCustomerId(apply.getCustomerId());
            line.setProductId(apply.getProductId());
            line.setTotalAmount(offer.getApprovedAmount());
            line.setUsedAmount(BigDecimal.ZERO);
            line.setAvailableAmount(offer.getApprovedAmount());
            line.setFrozenAmount(BigDecimal.ZERO);
            line.setCurrency(offer.getCurrency());
            line.setEffectiveDate(now);
            line.setExpireDate(creditExpireDate);
            line.setVersion(0);
            line.setBizStatus(CreditLineStatusEnum.NORMAL.getCode());
            line.setCreateTime(now);
            lineMapper.insert(line);
        } else if (!CreditLineStatusEnum.NORMAL.getCode().equals(line.getBizStatus())) {
            throw new ServiceException("已存在不可用额度账户,不能重复激活");
        }
        version.setStatus(SIGNED);
        versionMapper.updateById(version);
        apply.setBizStatus(GrantBizStatusEnum.EFFECTIVE.getCode());
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        if (apply.getApproveTime() == null) {
            apply.setApproveTime(now);
        }
        applyMapper.updateById(apply);
        record(apply, ProcessStatusEnum.SUCCESS.getCode(), ProcessStatusEnum.SUCCESS.getCode(),
            GrantBizStatusEnum.PENDING_SIGN.getCode(), GrantBizStatusEnum.EFFECTIVE.getCode(),
            "OFFER_SIGN_EFFECTIVE", "customer", request.getRequestId());
        RemoteCreditActionVo result = receipt(command, "OFFER_SIGN");
        result.setLineStatus(line.getBizStatus());
        result.setTotalAmount(line.getTotalAmount());
        result.setAvailableAmount(line.getAvailableAmount());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyRiskResult(Long applyId, RiskResult result) {
        CreditApply apply = applyMapper.selectById(applyId);
        if (apply == null || result == null) {
            return;
        }
        if (StringUtils.isBlank(result.getRequestId()) && StringUtils.isNotBlank(result.getEventId())
            && result.getEventId().startsWith("CREDIT:")) {
            result.setRequestId(result.getEventId().substring("CREDIT:".length()));
        }
        if (StringUtils.isBlank(result.getRequestId())) {
            return;
        }
        CreditApplyVersion version = versionMapper.lambda()
            .eq(CreditApplyVersion::getApplyId, applyId)
            .eq(CreditApplyVersion::getRiskRequestId, result.getRequestId()).one();
        if (version == null) {
            return;
        }
        fillRisk(version, result, apply);
        versionMapper.updateById(version);
        CreditApplyVersion latest = latestVersion(applyId);
        if (latest == null || !Objects.equals(latest.getVersionId(), version.getVersionId())
            || !FROZEN.equals(version.getStatus())) {
            return;
        }
        if ("FAIL".equals(result.getProcessStatus()) || "FAIL".equals(result.getRiskResult())) {
            apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            copyRiskToApply(apply, version, result);
            applyMapper.updateById(apply);
            return;
        }
        if ("REJECT".equals(result.getRiskResult()) && Boolean.TRUE.equals(result.getFinalFlag())) {
            version.setStatus(REJECTED);
            versionMapper.updateById(version);
            copyRiskToApply(apply, version, result);
            apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
            apply.setBizStatus(GrantBizStatusEnum.REJECTED.getCode());
            apply.setApprover("risk-system");
            apply.setApproveTime(LocalDateTime.now());
            apply.setApproveOpinion(StringUtils.substring(reason(result), 0, 500));
            applyMapper.updateById(apply);
            record(apply, ProcessStatusEnum.PROCESSING.getCode(), ProcessStatusEnum.SUCCESS.getCode(),
                GrantBizStatusEnum.APPLYING.getCode(), GrantBizStatusEnum.REJECTED.getCode(),
                "VERSIONED_RISK_FINAL_REJECT", "risk-system", result.getEventId());
            return;
        }
        if (!"PASS".equals(result.getRiskResult()) || !Boolean.TRUE.equals(result.getFinalFlag())) {
            copyRiskToApply(apply, version, result);
            apply.setProcessStatus(ProcessStatusEnum.PROCESSING.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            applyMapper.updateById(apply);
            return;
        }
        CreditProduct product = productMapper.selectById(apply.getProductId());
        BigDecimal amount = result.getSuggestAmount() != null ? result.getSuggestAmount() : apply.getApplyAmount();
        BigDecimal rate = result.getRate() != null ? result.getRate()
            : product == null ? null : product.getInterestRate();
        Integer term = apply.getApplyTerm();
        String invalid = suggestionValidator.validate(apply, product, result, amount, term, rate, false);
        if (invalid != null) {
            version.setStatus(BLOCKED);
            version.setRiskReasonSummary(invalid);
            versionMapper.updateById(version);
            copyRiskToApply(apply, version, result);
            apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            apply.setRiskReasonSummary(invalid);
            applyMapper.updateById(apply);
            return;
        }
        try {
            createOffer(apply, version, product, result, amount, term, rate);
        } catch (ServiceException exception) {
            version.setStatus(BLOCKED);
            version.setRiskReasonSummary(exception.getMessage());
            versionMapper.updateById(version);
            apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            apply.setRiskReasonSummary(exception.getMessage());
            applyMapper.updateById(apply);
        }
    }

    @Override
    public void assertDownPaymentAllowed(CreditApply apply, CreditContract contract,
                                         RemoteInstallmentPaymentBo request) {
        if (apply == null || !handles(apply.getApplyId())) {
            return;
        }
        if (request == null || !Objects.equals(apply.getMallUserId(), request.getCustomerId())) {
            throw new ServiceException("首付请求的商城客户与版本化授信申请归属不一致");
        }
        CreditApprovedOffer offer = offerMapper.lambda().eq(CreditApprovedOffer::getApplyId, apply.getApplyId())
            .eq(CreditApprovedOffer::getStatus, OFFER_SIGNED).one();
        if (offer == null || offer.getAcceptedAt() == null || offer.getSignedAt() == null) {
            throw new ServiceException("当前方案未完成客户确认并签署生效,不能发起首付");
        }
        if (contract == null || !Objects.equals(contract.getContractId(), offer.getContractId())
            || !CreditContractStatusEnum.EFFECTIVE.getCode().equals(contract.getBizStatus())
            || !"SIGNED".equals(contract.getProcessStatus())
            || !Objects.equals(contract.getCustomerId(), offer.getCustomerId())
            || !Objects.equals(contract.getCustomerId(), apply.getCustomerId())) {
            throw new ServiceException("授信合同与当前已签方案不匹配或未生效,不能发起首付");
        }
        CreditLine line = lineMapper.lambda().eq(CreditLine::getCreditContractId, contract.getContractId()).one();
        if (line == null || !CreditLineStatusEnum.NORMAL.getCode().equals(line.getBizStatus())
            || line.getTotalAmount() == null || line.getTotalAmount().signum() <= 0) {
            throw new ServiceException("授信额度尚未激活,不能发起首付");
        }
        if (request.getAmount() == null || apply.getDownPayment() == null
            || request.getAmount().compareTo(apply.getDownPayment()) != 0
            || request.getAmount().compareTo(offer.getApprovedAmount()) >= 0) {
            throw new ServiceException("首付金额与已接受方案或申请不一致");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteCreditActionVo cancelGrant(CreditApply apply, RemoteCreditCancelBo request) {
        if (apply == null || request == null || !handles(apply.getApplyId())) {
            throw new ServiceException("版本化授信取消对象不存在");
        }
        if (StringUtils.isNotBlank(apply.getCancelRequestId())) {
            if (!Objects.equals(apply.getCancelRequestId(), request.getRequestId())) {
                throw new ServiceException("同一商城订单的取消请求号不一致");
            }
            return cancelReceipt(apply, request.getRequestId());
        }
        if (ProcessStatusEnum.CANCELED.getCode().equals(apply.getProcessStatus())) {
            throw new ServiceException("授信申请已取消但没有匹配的取消请求号");
        }
        CreditContract contract = contractMapper.lambda().eq(CreditContract::getApplyId, apply.getApplyId()).one();
        CreditLine line = contract == null ? null : lineMapper.lambda()
            .eq(CreditLine::getCreditContractId, contract.getContractId()).one();
        if (line != null && line.getUsedAmount() != null && line.getUsedAmount().signum() > 0) {
            throw new ServiceException("授信额度已占用，不允许普通取消");
        }
        LocalDateTime now = LocalDateTime.now();
        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        apply.setCancelRequestId(request.getRequestId());
        apply.setCancelTime(now);
        apply.setCancelReason(request.getReason());
        apply.setProcessStatus(ProcessStatusEnum.CANCELED.getCode());
        apply.setBizStatus(GrantBizStatusEnum.INVALID.getCode());
        applyMapper.updateById(apply);
        for (CreditApplyVersion version : versionMapper.lambda()
            .eq(CreditApplyVersion::getApplyId, apply.getApplyId()).list()) {
            if (!SUPERSEDED.equals(version.getStatus())) {
                version.setStatus(SUPERSEDED);
                versionMapper.updateById(version);
            }
        }
        for (CreditApprovedOffer offer : offerMapper.lambda()
            .eq(CreditApprovedOffer::getApplyId, apply.getApplyId()).list()) {
            if (!OFFER_REPLACED.equals(offer.getStatus())) {
                offer.setStatus(OFFER_CANCELLED);
                offer.setReplacedAt(now);
                offerMapper.updateById(offer);
            }
        }
        if (contract != null) {
            contract.setBizStatus(CreditContractStatusEnum.TERMINATED.getCode());
            contractMapper.updateById(contract);
        }
        if (line != null) {
            line.setBizStatus(CreditLineStatusEnum.CLOSED.getCode());
            lineMapper.updateById(line);
        }
        record(apply, fromProcess, ProcessStatusEnum.CANCELED.getCode(), fromBiz,
            GrantBizStatusEnum.INVALID.getCode(), "VERSIONED_GRANT_CANCEL", "system", request.getRequestId());
        return cancelReceipt(apply, request.getRequestId());
    }

    private RemoteCreditActionVo cancelReceipt(CreditApply apply, String requestId) {
        RemoteCreditActionVo receipt = new RemoteCreditActionVo();
        receipt.setActionRequestId(requestId);
        receipt.setActionType("CANCEL_INSTALLMENT_CREDIT");
        receipt.setStatus("SUCCESS");
        receipt.setReason(apply.getCancelReason());
        receipt.setFinishedTime(apply.getCancelTime());
        return receipt;
    }

    private void createOffer(CreditApply apply, CreditApplyVersion version, CreditProduct product,
                             RiskResult risk, BigDecimal amount, Integer term, BigDecimal rate) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime validUntil = now.plusMinutes(OFFER_VALID_MINUTES);
        if (product.getExpireDate() != null && product.getExpireDate().isBefore(validUntil)) {
            validUntil = product.getExpireDate();
        }
        if (!validUntil.isAfter(now)) {
            throw new ServiceException("授信产品已过期,不能生成可接受方案");
        }
        LoanContract previewContract = new LoanContract();
        previewContract.setPrincipal(amount);
        previewContract.setLoanTerm(term);
        previewContract.setInterestRate(rate);
        previewContract.setRepayMethod(product.getRepayMethod());
        previewContract.setDisburseTime(now);
        RepayPlanResult calculated = repayPlanEngine.generate(previewContract, product.getTaxRate(),
            product.getFeeRate());
        List<RemoteRepayScheduleVo> preview = calculated.getSchedules().stream().map(this::scheduleVo).toList();
        CreditContract contract = contractMapper.lambda().eq(CreditContract::getApplyId, apply.getApplyId()).one();
        if (contract == null) {
            contract = new CreditContract();
            contract.setContractId(IdWorker.getId());
            contract.setContractNo("CC" + contract.getContractId());
            contract.setApplyId(apply.getApplyId());
            contract.setCustomerId(apply.getCustomerId());
            contract.setProductId(apply.getProductId());
            contract.setCurrency(apply.getCurrency());
            contract.setPartnerReqNo(apply.getPartnerReqNo());
            contract.setCreateTime(now);
        }
        contract.setContractAmount(amount);
        contract.setInterestRate(rate);
        contract.setCatRate(product.getCatRate());
        contract.setSignDate(null);
        contract.setEffectiveDate(null);
        contract.setExpireDate(product.getExpireDate());
        contract.setProcessStatus("SIGNING");
        contract.setBizStatus("PENDING");
        if (contract.getContractId() != null && contractMapper.selectById(contract.getContractId()) != null) {
            contractMapper.updateById(contract);
        } else {
            contractMapper.insert(contract);
        }
        CreditApprovedOffer offer = new CreditApprovedOffer();
        offer.setOfferId(IdWorker.getId());
        offer.setOfferNo("OF" + offer.getOfferId());
        offer.setApplyId(apply.getApplyId());
        offer.setVersionId(version.getVersionId());
        offer.setVersionNo(version.getVersionNo());
        offer.setOfferVersion(version.getVersionNo());
        offer.setCustomerId(apply.getCustomerId());
        offer.setProductId(apply.getProductId());
        offer.setMallOrderNo(apply.getMallOrderNo());
        offer.setApprovedAmount(amount);
        offer.setTerm(term);
        offer.setInterestRate(rate);
        offer.setFeeAmount(calculated.getTotalFee());
        offer.setTaxAmount(calculated.getTotalTax());
        offer.setTotalAmount(calculated.getTotalAmount());
        offer.setCurrency(apply.getCurrency());
        offer.setRepaymentPreviewJson(json(preview));
        offer.setStatus(OFFER_ACTIVE);
        offer.setValidUntil(validUntil);
        offer.setContractId(contract.getContractId());
        offer.setContractVersion(version.getVersionNo());
        offer.setCreateTime(now);
        offerMapper.insert(offer);
        version.setStatus(OFFERED);
        versionMapper.updateById(version);
        copyRiskToApply(apply, version, risk);
        apply.setApproveAmount(amount);
        apply.setApproveTerm(term);
        apply.setApproveRate(rate);
        apply.setApproveTime(now);
        apply.setApprover("risk-system");
        apply.setApproveOpinion("版本化风控核准方案");
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPROVED_PENDING.getCode());
        applyMapper.updateById(apply);
        record(apply, ProcessStatusEnum.PROCESSING.getCode(), ProcessStatusEnum.SUCCESS.getCode(),
            GrantBizStatusEnum.APPLYING.getCode(), GrantBizStatusEnum.APPROVED_PENDING.getCode(),
            "VERSIONED_OFFER_READY", "risk-system", risk.getEventId());
    }

    private RemoteInstallmentPlanVo toPlan(CreditApprovedOffer offer) {
        RemoteInstallmentPlanVo plan = new RemoteInstallmentPlanVo();
        plan.setPlanId(offer.getOfferNo());
        plan.setPlanVersion(offer.getOfferVersion());
        plan.setStatus(planStatus(offer));
        plan.setAmount(offer.getApprovedAmount());
        plan.setTerm(offer.getTerm());
        plan.setInterestRate(offer.getInterestRate());
        plan.setFeeAmount(offer.getFeeAmount());
        plan.setTaxAmount(offer.getTaxAmount());
        plan.setTotalAmount(offer.getTotalAmount());
        plan.setCurrency(offer.getCurrency());
        plan.setExpireTime(offer.getValidUntil());
        if (StringUtils.isNotBlank(offer.getRepaymentPreviewJson())) {
            plan.setRepaymentPreview(new ArrayList<>(jsonMapper.readValue(offer.getRepaymentPreviewJson(),
                new TypeReference<List<RemoteRepayScheduleVo>>() { })));
        }
        return plan;
    }

    private RemoteRepayScheduleVo scheduleVo(RepaySchedule source) {
        RemoteRepayScheduleVo target = new RemoteRepayScheduleVo();
        target.setPeriod(source.getPeriod());
        target.setDueDate(source.getDueDate());
        target.setPrincipal(source.getPrincipal());
        target.setInterest(source.getInterest());
        target.setFee(source.getFee());
        target.setTax(source.getTax());
        target.setOverdueFee(source.getOverdueFee());
        target.setPaidPrincipal(source.getPaidPrincipal());
        target.setPaidInterest(source.getPaidInterest());
        target.setPaidFee(source.getPaidFee());
        target.setPaidTax(source.getPaidTax());
        target.setRemainAmount(source.getRemainAmount());
        target.setBizStatus(source.getBizStatus());
        target.setSettleDate(source.getSettleDate());
        return target;
    }

    private void fillRisk(CreditApplyVersion version, RiskResult result, CreditApply apply) {
        version.setRiskDecisionId(result.getDecisionId());
        version.setRiskProcessStatus(result.getProcessStatus());
        version.setRiskResult(result.getRiskResult());
        version.setRiskFinalFlag(Boolean.TRUE.equals(result.getFinalFlag()) ? "Y" : "N");
        version.setRiskReasonSummary(reason(result));
        version.setRiskSuggestAmount(result.getSuggestAmount());
        version.setRiskSuggestTerm(apply.getApplyTerm());
        version.setRiskSuggestRate(result.getRate());
    }

    private void copyRiskToApply(CreditApply apply, CreditApplyVersion version, RiskResult result) {
        apply.setRiskDecisionId(result.getDecisionId());
        apply.setRiskProcessStatus(version.getRiskProcessStatus());
        apply.setRiskResult(version.getRiskResult());
        apply.setRiskFinalFlag(version.getRiskFinalFlag());
        apply.setRiskReasonSummary(version.getRiskReasonSummary());
        apply.setRiskScore(result.getScore() == null ? null
            : result.getScore().setScale(0, RoundingMode.HALF_UP).intValue());
        apply.setRiskSuggestAmount(version.getRiskSuggestAmount());
        apply.setRiskSuggestTerm(version.getRiskSuggestTerm());
        apply.setRiskSuggestRate(version.getRiskSuggestRate());
    }

    private void supersedeOtherVersions(Long applyId, Integer currentVersion) {
        List<CreditApplyVersion> versions = versionMapper.lambda()
            .eq(CreditApplyVersion::getApplyId, applyId).list();
        for (CreditApplyVersion item : versions) {
            if (Objects.equals(item.getVersionNo(), currentVersion) || SUPERSEDED.equals(item.getStatus())
                || REJECTED.equals(item.getStatus()) || BLOCKED.equals(item.getStatus())) {
                continue;
            }
            item.setStatus(SUPERSEDED);
            versionMapper.updateById(item);
        }
        List<CreditApprovedOffer> offers = offerMapper.lambda()
            .eq(CreditApprovedOffer::getApplyId, applyId).list();
        LocalDateTime now = LocalDateTime.now();
        for (CreditApprovedOffer offer : offers) {
            if (OFFER_SIGNED.equals(offer.getStatus())) {
                throw new ServiceException("已有签署生效方案，不能通过新版本覆盖");
            }
            if (OFFER_ACTIVE.equals(offer.getStatus()) || OFFER_CONFIRMED.equals(offer.getStatus())) {
                offer.setStatus(OFFER_REPLACED);
                offer.setReplacedAt(now);
                offerMapper.updateById(offer);
            }
        }
    }

    private void supersedeDraft(CreditApplyVersion draft) {
        draft.setStatus(SUPERSEDED);
        versionMapper.updateById(draft);
    }

    private CreditApplyVersion latestVersion(Long applyId) {
        return versionMapper.lambda().eq(CreditApplyVersion::getApplyId, applyId)
            .orderByDesc(CreditApplyVersion::getVersionNo).last("limit 1").one();
    }

    private CreditApprovedOffer currentOffer(Long applyId) {
        return offerMapper.lambda().eq(CreditApprovedOffer::getApplyId, applyId)
            .ne(CreditApprovedOffer::getStatus, OFFER_REPLACED)
            .orderByDesc(CreditApprovedOffer::getOfferVersion, CreditApprovedOffer::getOfferId)
            .last("limit 1").one();
    }

    private CreditApplyVersion requireVersion(Long applyId, Integer versionNo) {
        CreditApplyVersion version = versionMapper.lambda().eq(CreditApplyVersion::getApplyId, applyId)
            .eq(CreditApplyVersion::getVersionNo, versionNo).one();
        if (version == null) {
            throw new ServiceException("授信申请版本不存在");
        }
        return version;
    }

    private CreditApprovedOffer requireOffer(Long offerId, Long applyId, Integer version) {
        CreditApprovedOffer offer = offerId == null ? null : offerMapper.selectById(offerId);
        if (offer == null || !Objects.equals(offer.getApplyId(), applyId)
            || !Objects.equals(offer.getOfferVersion(), version)) {
            throw new ServiceException("核准方案、申请或版本不匹配");
        }
        return offer;
    }

    private CreditApply requireOwnedApply(String applyNo, String mallOrderNo, Long customerUserId) {
        CreditApply apply = applyMapper.lambda().eq(CreditApply::getApplyNo, applyNo)
            .eq(CreditApply::getMallOrderNo, mallOrderNo).eq(CreditApply::getMallUserId, customerUserId).one();
        if (apply == null) {
            throw new ServiceException("授信申请或商城客户归属不匹配");
        }
        return apply;
    }

    private CreditApply requireOwnedApplyById(Long applyId, Long customerUserId, String mallOrderNo) {
        CreditApply apply = applyMapper.selectById(applyId);
        if (apply == null || !Objects.equals(apply.getMallUserId(), customerUserId)
            || !Objects.equals(apply.getMallOrderNo(), mallOrderNo)) {
            throw new ServiceException("授信申请或商城客户归属不匹配");
        }
        return apply;
    }

    private void requireKycAndConsent(CreditApply apply) {
        requireKyc(apply);
        List<CreditCustomerConsent> consents = consentMapper.lambda()
            .eq(CreditCustomerConsent::getApplyId, apply.getApplyId())
            .eq(CreditCustomerConsent::getConsentType, identityProperties.getRequiredConsentType())
            .orderByDesc(CreditCustomerConsent::getId).list();
        CreditCustomerConsent consent = consents == null || consents.isEmpty() ? null : consents.getFirst();
        if (consent == null || consent.getRevokedTime() != null || StringUtils.isBlank(consent.getEvidence())
            || !ConsentMethodEnum.satisfies(consent.getConsentMethod(), ConsentMethodEnum.EXPRESS.getCode())) {
            throw new ServiceException("授信所需授权不存在、已撤回或证据无效");
        }
    }

    private void requireKyc(CreditApply apply) {
        if (!"PASS".equals(identityService.currentKycStatus(apply.getApplyId()))) {
            throw new ServiceException("客户尚未完成要求的身份验证");
        }
    }

    /** 草稿保存时同步当前明示授权，使授权前置的 OCR 可以读取同一条权威记录。 */
    private void syncDraftIdentityConsent(CreditApply apply, RemoteApplyMessage application) {
        String requiredType = identityProperties.getRequiredConsentType();
        consentService.revokeActiveConsents(apply.getApplyId(), requiredType);
        if (application.getConsents() == null) {
            return;
        }
        for (ConsentInfo consent : application.getConsents()) {
            if (satisfiesRequiredConsent(consent)) {
                consentService.saveConsents(List.of(consent), apply.getApplyId(), apply.getCustomerId(),
                    application.getCustomerInfo());
                return;
            }
        }
    }

    /** 正式提交请求必须携带当前配置要求的有效授权，随后由资料落库一并持久化。 */
    private void requireSubmittedConsent(RemoteApplyMessage application) {
        List<ConsentInfo> consents = application == null ? null : application.getConsents();
        boolean granted = consents != null && consents.stream().anyMatch(consent -> consent != null
            && satisfiesRequiredConsent(consent));
        if (!granted) {
            throw new ServiceException("授信所需授权不存在、已撤回或证据无效");
        }
    }

    private boolean satisfiesRequiredConsent(ConsentInfo consent) {
        String requiredType = identityProperties.getRequiredConsentType();
        return StringUtils.isNotBlank(requiredType) && StringUtils.equals(requiredType, consent.getConsentType())
            && StringUtils.isNotBlank(consent.getNoticeVersion())
            && consent.getConsentTime() != null
            && StringUtils.isNotBlank(consent.getEvidence())
            && ConsentMethodEnum.satisfies(consent.getConsentMethod(), ConsentMethodEnum.EXPRESS.getCode());
    }

    private void requireCustomerActor(String actorType) {
        if (!CUSTOMER_ACTOR.equals(actorType)) {
            throw new ServiceException("仅客户本人可以确认方案或签署合同");
        }
    }

    private void requireCommand(CreditInstallmentCommand command, String type, String hash, Long applyId) {
        if (!type.equals(command.getCommandType()) || !Objects.equals(applyId, command.getApplyId())
            || !Objects.equals(hash, command.getRequestHash())) {
            throw new ServiceException("相同请求号已被不同命令或内容使用");
        }
    }

    private CreditInstallmentCommand newCommand(String requestId, String type, CreditApply apply,
                                                CreditApprovedOffer offer, String hash, LocalDateTime now) {
        CreditInstallmentCommand command = new CreditInstallmentCommand();
        command.setCommandId(IdWorker.getId());
        command.setRequestId(requestId);
        command.setCommandType(type);
        command.setApplyId(apply.getApplyId());
        command.setMallOrderNo(apply.getMallOrderNo());
        command.setCustomerId(apply.getCustomerId());
        command.setContractId(offer.getContractId());
        command.setContractVersion(offer.getContractVersion());
        command.setRequestHash(hash);
        command.setReceiptNo("V2" + command.getCommandId());
        command.setVersion(0);
        command.setCreateTime(now);
        return command;
    }

    private RemoteCreditActionVo receipt(CreditInstallmentCommand command, String type) {
        RemoteCreditActionVo vo = new RemoteCreditActionVo();
        vo.setActionRequestId(command.getRequestId());
        vo.setReceiptNo(command.getReceiptNo());
        vo.setStatus("SUCCESS");
        vo.setActionType(type);
        vo.setContractId(command.getContractId());
        vo.setContractVersion(command.getContractVersion());
        vo.setFinishedTime(command.getCreateTime());
        return vo;
    }

    private RemoteCreditActionVo existingSuccessReceipt(CreditApply apply, CreditApprovedOffer offer, String type) {
        RemoteCreditActionVo vo = new RemoteCreditActionVo();
        vo.setActionRequestId(offer.getAcceptedRequestId());
        vo.setReceiptNo("OFFER-" + offer.getOfferId());
        vo.setStatus("SUCCESS");
        vo.setActionType(type);
        vo.setReason("已存在客户确认结果");
        vo.setContractId(offer.getContractId());
        vo.setContractVersion(offer.getContractVersion());
        vo.setFinishedTime(offer.getAcceptedAt());
        return vo;
    }

    private RemoteCreditActionVo existingSignedReceipt(CreditApply apply, CreditApprovedOffer offer) {
        RemoteCreditActionVo vo = new RemoteCreditActionVo();
        vo.setActionRequestId(offer.getSignedRequestId());
        vo.setReceiptNo("SIGN-" + offer.getOfferId());
        vo.setStatus("SUCCESS");
        vo.setActionType("OFFER_SIGN");
        vo.setReason("合同已生效，返回原签署结果");
        vo.setContractId(offer.getContractId());
        vo.setContractVersion(offer.getContractVersion());
        vo.setFinishedTime(offer.getSignedAt());
        CreditLine line = offer.getContractId() == null ? null : lineMapper.lambda()
            .eq(CreditLine::getCreditContractId, offer.getContractId()).one();
        if (line != null) {
            vo.setLineStatus(line.getBizStatus());
            vo.setTotalAmount(line.getTotalAmount());
            vo.setAvailableAmount(line.getAvailableAmount());
        }
        return vo;
    }

    private void validateCommercialTerms(CreditApply apply, RemoteApplyMessage message) {
        ApplyInfo info = message.getApplyInfo();
        if (!Objects.equals(apply.getProductId(), info.getProductId())
            || !Objects.equals(apply.getApplyTerm(), info.getApplyTerm())
            || !sameAmount(apply.getApplyAmount(), info.getApplyAmount())
            || !sameAmount(apply.getDownPayment(), info.getDownPayment())
            || !Objects.equals(apply.getCurrency(), StringUtils.blankToDefault(info.getCurrency(), "MXN"))
            || info.getGoodsPrice() == null
            || info.getGoodsPrice().subtract(info.getDownPayment()).compareTo(info.getApplyAmount()) != 0) {
            throw new ServiceException("正式资料的商品、首付、额度、期数或币种与原订单草稿不一致");
        }
    }

    private boolean sameAmount(BigDecimal left, BigDecimal right) {
        return left == null ? right == null : right != null && left.compareTo(right) == 0;
    }

    private void validateDraftCreate(RemoteCreditDraftCreateBo request) {
        if (request == null || StringUtils.isBlank(request.getRequestId()) || request.getCustomerUserId() == null
            || StringUtils.isBlank(request.getMallOrderNo()) || request.getApplication() == null) {
            throw new ServiceException("版本化授信草稿请求要素不完整");
        }
        validateApplication(request.getApplication());
        if (request.getRequestId().length() > 64 || request.getMallOrderNo().length() > 64) {
            throw new ServiceException("草稿请求号或商城订单号过长");
        }
    }

    private void validateDraftSave(RemoteCreditDraftSaveBo request) {
        if (request == null || StringUtils.isBlank(request.getRequestId())
            || request.getCustomerUserId() == null || StringUtils.isBlank(request.getMallOrderNo())
            || StringUtils.isBlank(request.getCreditApplyNo()) || request.getApplication() == null) {
            throw new ServiceException("版本化授信草稿保存要素不完整");
        }
        validateApplication(request.getApplication());
    }

    private void validateFormalSubmit(RemoteCreditFormalSubmitBo request) {
        if (request == null || StringUtils.isBlank(request.getRequestId())
            || request.getCustomerUserId() == null || StringUtils.isBlank(request.getMallOrderNo())
            || StringUtils.isBlank(request.getCreditApplyNo()) || request.getVersion() == null
            || request.getApplication() == null) {
            throw new ServiceException("版本化授信正式提交要素不完整");
        }
        validateApplication(request.getApplication());
    }

    private void validateApplication(RemoteApplyMessage message) {
        if (message.getHeader() == null || message.getCustomerInfo() == null || message.getApplyInfo() == null) {
            throw new ServiceException("授信申请报文头、客户或申请要素不完整");
        }
        ApplyInfo info = message.getApplyInfo();
        if (info.getGoodsPrice() == null || info.getGoodsPrice().signum() <= 0
            || info.getDownPayment() == null || info.getDownPayment().signum() < 0
            || info.getDownPayment().compareTo(info.getGoodsPrice()) >= 0
            || info.getApplyAmount() == null || info.getApplyAmount().signum() <= 0
            || info.getApplyTerm() == null || info.getApplyTerm() <= 0
            || info.getApplyAmount().compareTo(info.getGoodsPrice().subtract(info.getDownPayment())) != 0) {
            throw new ServiceException("授信申请商品价格、首付、额度和期数不合法");
        }
    }

    private void normalizeApplication(RemoteApplyMessage message, String mallOrderNo) {
        ApplyInfo info = message.getApplyInfo();
        info.setCurrency(StringUtils.blankToDefault(info.getCurrency(), "MXN"));
        info.setPurpose(StringUtils.blankToDefault(info.getPurpose(), "分期购买"));
        if (StringUtils.isBlank(info.getMallOrderNo())) {
            info.setMallOrderNo(mallOrderNo);
        }
        if (!Objects.equals(info.getMallOrderNo(), mallOrderNo)) {
            throw new ServiceException("授信申请中的商城订单归属不一致");
        }
        if (StringUtils.isBlank(message.getHeader().getPartnerReqNo())) {
            message.getHeader().setPartnerReqNo(mallOrderNo);
        }
    }

    private boolean isExpired(CreditApprovedOffer offer) {
        return offer.getValidUntil() == null || !offer.getValidUntil().isAfter(LocalDateTime.now());
    }

    private String effectiveOfferStatus(CreditApprovedOffer offer) {
        if ((OFFER_ACTIVE.equals(offer.getStatus()) || OFFER_CONFIRMED.equals(offer.getStatus()))
            && isExpired(offer)) {
            return OFFER_EXPIRED;
        }
        return offer.getStatus();
    }

    private String planStatus(CreditApprovedOffer offer) {
        if (OFFER_SIGNED.equals(offer.getStatus())) {
            return OFFER_SIGNED;
        }
        if (OFFER_CONFIRMED.equals(offer.getStatus())) {
            return OFFER_CONFIRMED;
        }
        if (isExpired(offer)) {
            return OFFER_EXPIRED;
        }
        return "AVAILABLE";
    }

    private String resolveNextStep(CreditApply apply, CreditApplyVersion version, CreditApprovedOffer offer,
                                   RemoteCreditGrantStateVo state) {
        if (!"PASS".equals(identityService.currentKycStatus(apply.getApplyId()))) {
            return "IDENTITY";
        }
        if (offer == null) {
            if (REJECTED.equals(version == null ? null : version.getStatus())) {
                return "REJECTED";
            }
            return version != null && DRAFT.equals(version.getStatus()) ? "SUBMIT" : "RISK";
        }
        String status = effectiveOfferStatus(offer);
        if (OFFER_ACTIVE.equals(status)) {
            return "CONFIRM";
        }
        if (OFFER_CONFIRMED.equals(status)) {
            return "SIGN";
        }
        if (OFFER_SIGNED.equals(status) && Boolean.TRUE.equals(state.getContractEffective())) {
            return downPaymentSucceeded(apply) ? "DELIVERY" : "DOWN_PAYMENT";
        }
        if (OFFER_EXPIRED.equals(status) || OFFER_REPLACED.equals(status) || OFFER_CANCELLED.equals(status)) {
            return "OFFER_UNAVAILABLE";
        }
        return "UNKNOWN";
    }

    private boolean downPaymentSucceeded(CreditApply apply) {
        return paymentOrderMapper.selectCount(Wrappers.<CreditPaymentOrder>lambdaQuery()
            .eq(CreditPaymentOrder::getPaymentType, "DOWN_PAYMENT")
            .eq(CreditPaymentOrder::getBusinessId, apply.getApplyId())
            .eq(CreditPaymentOrder::getStatus, "SUCCESS")) > 0;
    }

    private void record(CreditApply apply, String fromProcess, String toProcess, String fromBiz, String toBiz,
                        String action, String operator, String eventId) {
        bizStatusLogService.recordTransition("CREDIT", apply.getApplyId(), apply.getApplyNo(),
            fromProcess, toProcess, fromBiz, toBiz, action, operator, apply.getRiskDecisionId(), eventId);
    }

    private RemoteCreditVersionVo toVersionVo(CreditApply apply, CreditApplyVersion version, boolean duplicated) {
        RemoteCreditVersionVo vo = new RemoteCreditVersionVo();
        vo.setApplyId(apply.getApplyId());
        vo.setApplyNo(apply.getApplyNo());
        vo.setCustomerUserId(apply.getMallUserId());
        vo.setCreditCustomerId(apply.getCustomerId());
        vo.setMallOrderNo(apply.getMallOrderNo());
        vo.setVersion(version.getVersionNo());
        vo.setRequestId(StringUtils.blankToDefault(version.getFrozenRequestId(), version.getRequestId()));
        vo.setStatus(version.getStatus());
        vo.setDuplicated(duplicated);
        vo.setMessage(duplicated ? "重复请求,返回首次受理版本" : "版本化授信申请已受理");
        return vo;
    }

    private String versionRiskRequestId(String applyNo, Integer versionNo) {
        return applyNo + "-V" + versionNo;
    }

    private String draftHash(String requestId, Long customerUserId, String mallOrderNo, String payloadHash) {
        return sha256(requestId + "|" + customerUserId + "|" + mallOrderNo + "|" + payloadHash);
    }

    private String formalHash(RemoteCreditFormalSubmitBo request, String payloadHash) {
        return sha256(request.getRequestId() + "|" + request.getCustomerUserId() + "|"
            + request.getMallOrderNo() + "|" + request.getCreditApplyNo() + "|" + request.getVersion()
            + "|" + payloadHash);
    }

    private String confirmHash(RemoteCreditOfferConfirmBo request) {
        return sha256(OFFER_CONFIRM_COMMAND + "|" + request.getRequestId() + "|" + request.getActorType() + "|"
            + request.getCustomerUserId() + "|" + request.getMallOrderNo() + "|" + request.getCreditApplyNo()
            + "|" + request.getOfferId() + "|" + request.getOfferVersion());
    }

    private String signHash(RemoteCreditOfferSignBo request) {
        return sha256(OFFER_SIGN_COMMAND + "|" + request.getRequestId() + "|" + request.getActorType() + "|"
            + request.getCustomerUserId() + "|" + request.getMallOrderNo() + "|" + request.getCreditApplyNo()
            + "|" + request.getOfferId() + "|" + request.getOfferVersion() + "|" + request.getContractId()
            + "|" + request.getContractVersion() + "|" + request.getEvidenceResourceRef() + "|"
            + request.getEvidenceSha256());
    }

    private void validateConfirm(RemoteCreditOfferConfirmBo request) {
        if (request == null || StringUtils.isBlank(request.getRequestId())
            || StringUtils.isBlank(request.getActorType()) || request.getCustomerUserId() == null
            || StringUtils.isBlank(request.getMallOrderNo()) || StringUtils.isBlank(request.getCreditApplyNo())
            || request.getOfferId() == null || request.getOfferVersion() == null) {
            throw new ServiceException("方案确认要素不完整");
        }
    }

    private void validateSign(RemoteCreditOfferSignBo request) {
        if (request == null || StringUtils.isBlank(request.getRequestId())
            || StringUtils.isBlank(request.getActorType()) || request.getCustomerUserId() == null
            || StringUtils.isBlank(request.getMallOrderNo()) || StringUtils.isBlank(request.getCreditApplyNo())
            || request.getOfferId() == null || request.getOfferVersion() == null
            || request.getContractId() == null || request.getContractVersion() == null
            || StringUtils.isBlank(request.getEvidenceResourceRef())
            || request.getEvidenceSha256() == null || !request.getEvidenceSha256().matches("[a-fA-F0-9]{64}")) {
            throw new ServiceException("合同签署的版本、合同或证据不完整");
        }
    }

    private String json(Object value) {
        return jsonMapper.writeValueAsString(value);
    }

    private String sha256(String value) {
        return DigestUtil.sha256Hex(value);
    }

    private String reason(RiskResult result) {
        String value = result.getReasons() == null || result.getReasons().isEmpty()
            ? result.getDegrade() : String.join(",", result.getReasons());
        if (StringUtils.isBlank(value)) {
            value = "无";
        }
        return value.substring(0, Math.min(value.length(), 1000));
    }
}
