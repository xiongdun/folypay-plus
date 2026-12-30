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
import com.folypay.credit.api.domain.RemoteCreditOfferRenewBo;
import com.folypay.credit.api.domain.RemoteCreditOfferSignBo;
import com.folypay.credit.api.domain.RemoteCreditOfferSelectBo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentBo;
import com.folypay.credit.api.domain.RemoteInstallmentPlanVo;
import com.folypay.credit.api.domain.RemoteRepayScheduleVo;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.ConsentInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.config.properties.CreditOfferProperties;
import com.folypay.credit.core.InstallmentProductResolver;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RepayPlanResult;
import com.folypay.credit.core.contract.MexicanInstallmentContractRenderer;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.core.RiskSuggestionResolution;
import com.folypay.credit.core.RiskSuggestionValidator;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditApprovedOffer;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditProductRiskConfig;
import com.folypay.credit.domain.CreditRiskStepUp;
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
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.mapper.CreditCustomerFinanceMapper;
import com.folypay.credit.mapper.CreditInstallmentCommandMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.CreditRiskStepUpMapper;
import com.folypay.credit.service.FraudDispositionReceiptService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.CreditOfferLifecycle;
import com.folypay.credit.service.CreditProductRiskConfigService;
import com.folypay.credit.service.ICreditConsentService;
import com.folypay.credit.service.ICreditIntakeService;
import com.folypay.credit.service.ICustomerInfoService;
import com.folypay.credit.service.IIdentityVerificationService;
import com.folypay.credit.service.IVersionedCreditGrantService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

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
    public static final String OFFER_RENEW_COMMAND = "OFFER_RENEW_V1";
    public static final String OFFER_SELECT_COMMAND = "OFFER_SELECT_V1";
    public static final String PENDING_STEP_UP = "PENDING_STEP_UP";
    public static final String DELAYED = "DELAYED";
    public static final String TRIAL_OFFERED = "TRIAL_OFFERED";
    public static final String REDUCED_OFFERED = "REDUCED_OFFERED";
    public static final String SHORTENED_OFFERED = "SHORTENED_OFFERED";
    public static final String DOWN_PAYMENT_OFFERED = "DOWN_PAYMENT_OFFERED";
    private static final java.util.Set<String> CONFIRMABLE_STATUSES = java.util.Set.of(OFFERED, DELAYED,
        TRIAL_OFFERED, REDUCED_OFFERED, SHORTENED_OFFERED, DOWN_PAYMENT_OFFERED);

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
    private final MexicanInstallmentContractRenderer contractRenderer = new MexicanInstallmentContractRenderer();

    @Autowired(required = false)
    private CreditProductRiskConfigService productRiskConfigService;

    @Autowired(required = false)
    private CreditOfferLifecycle offerLifecycle = new CreditOfferLifecycle(new CreditOfferProperties());

    @Autowired(required = false)
    private CreditCustomerFinanceMapper financeMapper;

    @Autowired(required = false)
    private CreditRiskStepUpMapper stepUpMapper;

    @Autowired(required = false)
    private FraudDispositionReceiptService dispositionReceiptService;

    @Autowired(required = false)
    private CreditCustomerMapper creditCustomerMapper;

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
        Instant now = offerLifecycle.now();
        ZoneId systemZone = ZoneId.systemDefault();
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
            state.setOfferVersion(offer.getOfferVersion());
            state.setOfferStatus(offerLifecycle.effectiveStatus(offer, now));
            state.setAccepted(offer.getAcceptedAt() != null);
            state.setAcceptedTime(offer.getAcceptedAt());
            state.setSigned(offer.getSignedAt() != null);
            state.setSignedTime(offer.getSignedAt());
            state.setSignedAt(toOffsetTime(offer.getSignedAt(), systemZone));
            state.setPlan(toPlan(offer, now));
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
        state.setServerTime(offerLifecycle.serverTime(now));
        state.setCanConfirm(offer != null && "CONFIRM".equals(state.getNextStep())
            && OFFER_ACTIVE.equals(state.getOfferStatus()));
        state.setCanRenew(offer != null && offerLifecycle.canRenew(offer, now)
            && isRenewEligible(apply, latest, offer));
        state.setRequiredConsentType(identityProperties.getRequiredConsentType());
        if (latest != null) {
            state.setProfileSaved(Boolean.TRUE);
            LocalDateTime submitted = latest.getFrozenAt();
            if (submitted == null && !DRAFT.equals(latest.getStatus())) {
                submitted = latest.getUpdateTime() != null ? latest.getUpdateTime() : latest.getCreateTime();
            }
            state.setSubmittedTime(submitted);
            state.setSubmittedAt(toOffsetTime(submitted, systemZone));
        }
        if (apply != null && "Y".equals(apply.getRiskFinalFlag()) && "PASS".equals(apply.getRiskResult())) {
            state.setRiskPassedTime(apply.getApproveTime());
            state.setRiskPassedAt(toOffsetTime(apply.getApproveTime(), systemZone));
        }
        if (offer != null) {
            state.setOfferTime(offer.getCreateTime());
            state.setOfferAt(toOffsetTime(offer.getCreateTime(), offerLifecycle.zoneOf(offer)));
        }
        if (apply != null) {
            BigDecimal down = apply.getDownPayment() == null ? BigDecimal.ZERO : apply.getDownPayment();
            if (apply.getApplyAmount() != null) {
                state.setGoodsPrice(apply.getApplyAmount().add(down));
            }
            CreditProduct product = apply.getProductId() == null ? null : productMapper.selectById(apply.getProductId());
            if (product != null) {
                state.setMinApplyAmount(product.getMinAmount());
                BigDecimal approvedAmount = offer == null ? null : originalApprovedAmount(apply, offer);
                state.setMaxApplyAmount(approvedAmount != null
                    && (product.getMaxAmount() == null || approvedAmount.compareTo(product.getMaxAmount()) < 0)
                    ? approvedAmount : product.getMaxAmount());
                state.setMinTerm(product.getMinTerm() == null ? 1 : product.getMinTerm());
                Integer approvedTerm = offer == null ? null : originalApprovedTerm(apply, offer);
                state.setMaxTerm(product.getMaxTerm() == null ? approvedTerm
                    : approvedTerm == null ? product.getMaxTerm() : Math.min(product.getMaxTerm(), approvedTerm));
            }
            if (creditCustomerMapper != null && apply.getCustomerId() != null) {
                try {
                    CreditCustomer customer = creditCustomerMapper.selectById(apply.getCustomerId());
                    if (customer != null && StringUtils.isNotBlank(customer.getCurp())) {
                        String curp = customer.getCurp().trim();
                        state.setCurpLast4(curp.length() <= 4 ? curp : curp.substring(curp.length() - 4));
                    }
                } catch (RuntimeException exception) {
                    log.warn("读取授信客户CURP后四位失败: {}", exception.getClass().getSimpleName());
                }
            }
        }
        boolean riskPassed = apply != null && "Y".equals(apply.getRiskFinalFlag())
            && "PASS".equals(apply.getRiskResult());
        boolean selectableStatus = offer != null && OFFER_ACTIVE.equals(offerLifecycle.effectiveStatus(offer, now))
            && !OFFER_CONFIRMED.equals(offer.getStatus()) && !OFFER_SIGNED.equals(offer.getStatus())
            && offer.getAcceptedAt() == null && offer.getSignedAt() == null;
        state.setCanSelectPlan(riskPassed && selectableStatus);
        return state;
    }

    private OffsetDateTime toOffsetTime(LocalDateTime value, ZoneId zone) {
        return value == null ? null : value.atZone(zone).toOffsetDateTime();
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
            || !CONFIRMABLE_STATUSES.contains(version.getStatus()) || !"Y".equals(version.getRiskFinalFlag())
            || !"PASS".equals(version.getRiskResult())) {
            throw new ServiceException("方案来源版本不是当前有效最终通过版本");
        }
        requireKycAndConsent(apply);
        Instant confirmedAt = offerLifecycle.now();
        LocalDateTime now = LocalDateTime.ofInstant(confirmedAt, offerLifecycle.businessZone());
        LocalDateTime signValidUntil = signingDeadlineFor(offer, confirmedAt);
        if (!signValidUntil.atZone(offerLifecycle.zoneOf(offer)).toInstant().isAfter(confirmedAt)) {
            throw new ServiceException("授信产品已过期,不能确认方案");
        }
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
            .set(CreditApprovedOffer::getSignValidUntil, signValidUntil)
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
        String fromBiz = apply.getBizStatus();
        apply.setBizStatus(GrantBizStatusEnum.PENDING_SIGN.getCode());
        applyMapper.updateById(apply);
        record(apply, apply.getProcessStatus(), ProcessStatusEnum.SUCCESS.getCode(),
            fromBiz, GrantBizStatusEnum.PENDING_SIGN.getCode(),
            "OFFER_CONFIRM", "customer", request.getRequestId());
        return receipt(command, "OFFER_CONFIRM");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteCreditActionVo renewOffer(RemoteCreditOfferRenewBo request) {
        validateRenew(request);
        CreditApply apply = requireOwnedApply(request.getCreditApplyNo(), request.getMallOrderNo(),
            request.getCustomerUserId());
        CreditApprovedOffer offer = requireOffer(request.getOfferId(), apply.getApplyId(), request.getOfferVersion());
        String hash = renewHash(request);
        CreditInstallmentCommand existing = commandMapper.lambda()
            .eq(CreditInstallmentCommand::getRequestId, request.getRequestId()).one();
        if (existing != null) {
            requireCommand(existing, OFFER_RENEW_COMMAND, hash, apply.getApplyId());
            return receipt(existing, "OFFER_RENEW");
        }
        requireCustomerActor(request.getActorType());
        Instant renewedAt = offerLifecycle.now();
        if (!offerLifecycle.canRenew(offer, renewedAt)) {
            throw new ServiceException("当前方案仍有效或不允许重新获取");
        }
        CreditApprovedOffer current = currentOffer(apply.getApplyId());
        if (current == null || !Objects.equals(current.getOfferId(), offer.getOfferId())) {
            throw new ServiceException("方案版本已被替换，请刷新当前状态");
        }
        CreditApplyVersion version = requireVersion(apply.getApplyId(), offer.getVersionNo());
        if (!isRenewEligible(apply, version, offer, renewedAt)) {
            throw new ServiceException("当前申请不满足重新获取方案条件");
        }
        if (OFFER_SIGNED.equals(offer.getStatus()) || offer.getSignedAt() != null) {
            throw new ServiceException("方案已签署，不能重新获取方案");
        }
        if (downPaymentSucceeded(apply)) {
            throw new ServiceException("已有成功首付，不能重新获取方案");
        }
        CreditProduct product = productMapper.selectById(offer.getProductId());
        if (product == null) {
            throw new ServiceException("授信产品不存在，不能重新获取方案");
        }
        CreditContract contract = offer.getContractId() == null ? null : contractMapper.selectById(offer.getContractId());
        if (contract != null && (CreditContractStatusEnum.EFFECTIVE.getCode().equals(contract.getBizStatus())
            || "SIGNED".equals(contract.getProcessStatus()))) {
            throw new ServiceException("合同已生效，不能重新获取方案");
        }
        LocalDateTime now = LocalDateTime.ofInstant(renewedAt, java.time.ZoneId.systemDefault());
        CreditApprovedOffer renewed = nextOffer(offer, product, renewedAt, now);
        CreditInstallmentCommand command = newCommand(request.getRequestId(), OFFER_RENEW_COMMAND, apply, offer,
            hash, now);
        command.setPlanId(renewed.getOfferNo());
        command.setPlanVersion(renewed.getOfferVersion());
        command.setStatus("SUCCESS");
        try {
            commandMapper.insert(command);
        } catch (DuplicateKeyException exception) {
            CreditInstallmentCommand concurrent = commandMapper.lambda()
                .eq(CreditInstallmentCommand::getRequestId, request.getRequestId()).one();
            if (concurrent == null) {
                throw exception;
            }
            requireCommand(concurrent, OFFER_RENEW_COMMAND, hash, apply.getApplyId());
            return receipt(concurrent, "OFFER_RENEW");
        }
        int replaced = offerMapper.update(null, Wrappers.<CreditApprovedOffer>lambdaUpdate()
            .set(CreditApprovedOffer::getStatus, OFFER_REPLACED)
            .set(CreditApprovedOffer::getReplacedAt, now)
            .eq(CreditApprovedOffer::getOfferId, offer.getOfferId())
            .in(CreditApprovedOffer::getStatus, OFFER_ACTIVE, OFFER_CONFIRMED, OFFER_EXPIRED));
        if (replaced != 1) {
            throw new ServiceException("方案重新获取发生并发变化,请刷新");
        }
        offerMapper.insert(renewed);
        version.setStatus(OFFERED);
        versionMapper.updateById(version);
        String fromBiz = apply.getBizStatus();
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPROVED_PENDING.getCode());
        applyMapper.updateById(apply);
        record(apply, ProcessStatusEnum.SUCCESS.getCode(), ProcessStatusEnum.SUCCESS.getCode(),
            fromBiz, GrantBizStatusEnum.APPROVED_PENDING.getCode(),
            "OFFER_RENEW", "customer", request.getRequestId());
        RemoteCreditActionVo result = receipt(command, "OFFER_RENEW");
        result.setReason("已生成方案v" + renewed.getOfferVersion() + "，请重新核对确认");
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteCreditActionVo selectOffer(RemoteCreditOfferSelectBo request) {
        if (request == null || StringUtils.isBlank(request.getRequestId())
            || StringUtils.isBlank(request.getMallOrderNo()) || StringUtils.isBlank(request.getCreditApplyNo())
            || request.getCustomerUserId() == null || request.getDownPayment() == null
            || request.getDownPayment().signum() <= 0 || request.getTerm() == null || request.getTerm() <= 0) {
            throw new ServiceException(request != null && request.getDownPayment() != null
                && request.getDownPayment().signum() <= 0 ? "首付金额必须大于0"
                : "方案选择请求要素不完整，首付与期数必须有效");
        }
        requireCustomerActor(request.getActorType());
        if (request.getRequestId().length() > 64) {
            throw new ServiceException("方案选择请求号过长");
        }
        CreditApply apply = requireOwnedApply(request.getCreditApplyNo(), request.getMallOrderNo(),
            request.getCustomerUserId());
        CreditApprovedOffer signedOffer = offerMapper.lambda().eq(CreditApprovedOffer::getApplyId, apply.getApplyId())
            .eq(CreditApprovedOffer::getStatus, OFFER_SIGNED).one();
        if (signedOffer != null) {
            throw new ServiceException("合同已签署，不能修改首付或期数");
        }
        CreditApprovedOffer offer = currentOffer(apply.getApplyId());
        if (offer == null) {
            throw new ServiceException("当前没有可选择的核准方案");
        }
        if (OFFER_CONFIRMED.equals(offer.getStatus()) || OFFER_SIGNED.equals(offer.getStatus())
            || offer.getAcceptedAt() != null || offer.getSignedAt() != null) {
            throw new ServiceException("方案已确认或签署，不能修改首付或期数");
        }
        if (OFFER_CANCELLED.equals(offer.getStatus()) || OFFER_REPLACED.equals(offer.getStatus())) {
            throw new ServiceException("当前方案已失效，请刷新后重试");
        }
        if (!OFFER_ACTIVE.equals(offer.getStatus()) || isExpired(offer)) {
            throw new ServiceException("核准方案已过期，请重新获取方案后再选择");
        }
        CreditApplyVersion version = requireVersion(apply.getApplyId(), offer.getVersionNo());
        if (!Objects.equals(version.getVersionId(), offer.getVersionId())
            || !CONFIRMABLE_STATUSES.contains(version.getStatus())
            || !"Y".equals(version.getRiskFinalFlag()) || !"PASS".equals(version.getRiskResult())) {
            throw new ServiceException("风控尚未最终通过或当前版本不允许选择首付与期数");
        }
        CreditProduct product = productMapper.selectById(apply.getProductId());
        if (product == null) {
            throw new ServiceException("授信产品不存在");
        }
        BigDecimal oldDown = apply.getDownPayment() == null ? BigDecimal.ZERO : apply.getDownPayment();
        BigDecimal goodsPrice = apply.getApplyAmount().add(oldDown);
        BigDecimal downPayment = request.getDownPayment().setScale(2, RoundingMode.HALF_UP);
        if (downPayment.compareTo(goodsPrice) >= 0) {
            throw new ServiceException("首付金额不能大于或等于车价");
        }
        BigDecimal applyAmount = goodsPrice.subtract(downPayment).setScale(2, RoundingMode.HALF_UP);
        if (product.getMinAmount() != null && applyAmount.compareTo(product.getMinAmount()) < 0) {
            throw new ServiceException("分期金额不能低于产品最低金额" + product.getMinAmount());
        }
        BigDecimal maxAmount = product.getMaxAmount();
        BigDecimal approvedAmount = originalApprovedAmount(apply, offer);
        if (approvedAmount != null) {
            maxAmount = maxAmount == null || approvedAmount.compareTo(maxAmount) < 0
                ? approvedAmount : maxAmount;
        }
        if (maxAmount != null && applyAmount.compareTo(maxAmount) > 0) {
            throw new ServiceException("分期金额超过核准允许上限" + maxAmount);
        }
        int minTerm = product.getMinTerm() == null ? 1 : product.getMinTerm();
        Integer approvedTerm = originalApprovedTerm(apply, offer);
        int maxTerm = product.getMaxTerm() == null ? (approvedTerm == null ? request.getTerm() : approvedTerm)
            : approvedTerm == null ? product.getMaxTerm() : Math.min(product.getMaxTerm(), approvedTerm);
        int term = request.getTerm();
        if (term < minTerm || term > maxTerm) {
            throw new ServiceException("期数超出产品与核准允许范围(" + minTerm + "-" + maxTerm + ")");
        }
        String hash = sha256(String.join("|", request.getRequestId(), String.valueOf(apply.getApplyId()),
            downPayment.toPlainString(), String.valueOf(term)));
        CreditInstallmentCommand existing = commandMapper.lambda()
            .eq(CreditInstallmentCommand::getRequestId, request.getRequestId()).one();
        if (existing != null) {
            requireCommand(existing, OFFER_SELECT_COMMAND, hash, apply.getApplyId());
            return offerSelectReceipt(existing, offer);
        }
        Instant nowInstant = offerLifecycle.now();
        java.time.ZoneId zone = offerLifecycle.businessZone();
        LocalDateTime now = LocalDateTime.ofInstant(nowInstant, zone);
        LocalDateTime validUntil = offerLifecycle.capToProductExpiry(
            offerLifecycle.confirmationDeadline(nowInstant), product.getExpireDate(), zone);
        if (!validUntil.atZone(zone).toInstant().isAfter(nowInstant)) {
            throw new ServiceException("授信产品已过期，不能选择方案");
        }
        CreditContract contract = offer.getContractId() == null ? null : contractMapper.selectById(offer.getContractId());
        if (contract != null && (CreditContractStatusEnum.EFFECTIVE.getCode().equals(contract.getBizStatus())
            || "SIGNED".equals(contract.getProcessStatus()))) {
            throw new ServiceException("合同已签署，不能修改首付或期数");
        }
        BigDecimal rate = offer.getInterestRate() == null ? product.getInterestRate() : offer.getInterestRate();
        LoanContract previewContract = new LoanContract();
        previewContract.setPrincipal(applyAmount);
        previewContract.setLoanTerm(term);
        previewContract.setInterestRate(rate);
        previewContract.setRepayMethod(product.getRepayMethod());
        previewContract.setDisburseTime(now);
        RepayPlanResult calculated = repayPlanEngine.generate(previewContract, product.getTaxRate(),
            product.getFeeRate());
        List<RemoteRepayScheduleVo> preview = calculated.getSchedules().stream().map(this::scheduleVo).toList();
        if (contract != null) {
            contract.setContractAmount(applyAmount);
            contract.setInterestRate(rate);
            contract.setCatRate(calculated.getCatRate() != null ? calculated.getCatRate() : product.getCatRate());
            contract.setSignDate(null);
            contract.setEffectiveDate(null);
            contract.setProcessStatus("SIGNING");
            contract.setBizStatus("PENDING");
            contractMapper.updateById(contract);
        }
        CreditApprovedOffer highest = offerMapper.lambda().eq(CreditApprovedOffer::getApplyId, apply.getApplyId())
            .orderByDesc(CreditApprovedOffer::getOfferVersion, CreditApprovedOffer::getOfferId)
            .last("limit 1").one();
        int nextVersion = (highest == null ? offer.getOfferVersion() : highest.getOfferVersion()) + 1;
        CreditApprovedOffer target = new CreditApprovedOffer();
        target.setOfferId(IdWorker.getId());
        target.setOfferNo("OF" + target.getOfferId());
        target.setApplyId(apply.getApplyId());
        target.setVersionId(offer.getVersionId());
        target.setVersionNo(offer.getVersionNo());
        target.setOfferVersion(nextVersion);
        target.setCustomerId(offer.getCustomerId());
        target.setProductId(offer.getProductId());
        target.setMallOrderNo(offer.getMallOrderNo());
        target.setApprovedAmount(applyAmount);
        target.setTerm(term);
        target.setInterestRate(rate);
        target.setFeeAmount(calculated.getTotalFee());
        target.setTaxAmount(calculated.getTotalTax());
        target.setTotalAmount(calculated.getTotalAmount());
        target.setCurrency(offer.getCurrency());
        target.setRepaymentPreviewJson(json(preview));
        target.setStatus(OFFER_ACTIVE);
        target.setValidUntil(validUntil);
        target.setValidUntilZone(zone.getId());
        target.setContractId(offer.getContractId());
        target.setContractVersion(offer.getContractVersion());
        target.setRiskGrade(offer.getRiskGrade());
        target.setDispositionCode(offer.getDispositionCode());
        target.setRiskDecisionId(offer.getRiskDecisionId());
        target.setRiskSuggestAmount(offer.getRiskSuggestAmount());
        target.setRiskSuggestTerm(offer.getRiskSuggestTerm());
        target.setRiskSuggestRate(offer.getRiskSuggestRate());
        target.setCustomerMessageKey(offer.getCustomerMessageKey());
        target.setRiskConfigId(offer.getRiskConfigId());
        target.setRiskConfigVersion(offer.getRiskConfigVersion());
        target.setCatRate(calculated.getCatRate() != null ? calculated.getCatRate() : offer.getCatRate());
        target.setCatCalcVersion(offer.getCatCalcVersion());
        target.setEarliestDisburseTime(offer.getEarliestDisburseTime());
        target.setTrialFlag(offer.getTrialFlag());
        target.setDownPaymentAmount(downPayment);
        target.setDownPaymentRate(goodsPrice.signum() > 0
            ? downPayment.divide(goodsPrice, 6, RoundingMode.HALF_UP) : null);
        target.setCreateTime(now);
        CreditInstallmentCommand command = newCommand(request.getRequestId(), OFFER_SELECT_COMMAND, apply, offer,
            hash, now);
        // 同一授信合同可反复选择首付和期数并生成新方案版本；方案选择不受合同级唯一键约束。
        command.setContractId(null);
        command.setPlanId(target.getOfferNo());
        command.setPlanVersion(nextVersion);
        command.setStatus("SUCCESS");
        try {
            commandMapper.insert(command);
        } catch (DuplicateKeyException exception) {
            CreditInstallmentCommand concurrent = commandMapper.lambda()
                .eq(CreditInstallmentCommand::getRequestId, request.getRequestId()).one();
            if (concurrent == null) {
                throw exception;
            }
            requireCommand(concurrent, OFFER_SELECT_COMMAND, hash, apply.getApplyId());
            return offerSelectReceipt(concurrent, offer);
        }
        int replaced = offerMapper.update(null, Wrappers.<CreditApprovedOffer>lambdaUpdate()
            .set(CreditApprovedOffer::getStatus, OFFER_REPLACED)
            .set(CreditApprovedOffer::getReplacedAt, now)
            .eq(CreditApprovedOffer::getOfferId, offer.getOfferId())
            .eq(CreditApprovedOffer::getStatus, OFFER_ACTIVE));
        if (replaced != 1) {
            throw new ServiceException("方案选择发生并发变化,请刷新后重试");
        }
        offerMapper.insert(target);
        apply.setApplyAmount(applyAmount);
        apply.setApplyTerm(term);
        apply.setDownPayment(downPayment);
        applyMapper.updateById(apply);
        String fromBiz = apply.getBizStatus();
        record(apply, apply.getProcessStatus(), ProcessStatusEnum.SUCCESS.getCode(),
            fromBiz, GrantBizStatusEnum.APPROVED_PENDING.getCode(),
            "OFFER_SELECT", "customer", request.getRequestId());
        RemoteCreditActionVo result = offerSelectReceipt(command, offer);
        result.setReason("已生成方案v" + nextVersion + "，请重新核对确认");
        result.setPreviousAmount(offer.getApprovedAmount());
        result.setAdjustedAmount(applyAmount);
        result.setPreviousTerm(offer.getTerm());
        result.setAdjustedTerm(term);
        result.setPreviousRate(offer.getInterestRate());
        result.setAdjustedRate(rate);
        return result;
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
        if (offer.getEarliestDisburseTime() != null
            && offer.getEarliestDisburseTime().isAfter(LocalDateTime.now())) {
            throw new ServiceException("未到最早放款时间，不能激活额度或放款");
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
        CreditCustomer contractCustomer = creditCustomerMapper == null ? null
            : creditCustomerMapper.selectById(apply.getCustomerId());
        MexicanInstallmentContractRenderer.ContractDocument document = contractRenderer.render(
            apply, offer, contract, contractCustomer, request.getContractVersion(), jsonMapper);
        if (!Boolean.TRUE.equals(request.getContractReadConfirmed())) {
            throw new ServiceException("请先完整阅读合同后再上传签名并签署");
        }
        if (!Objects.equals(document.contentSha256(), request.getContractContentSha256())) {
            throw new ServiceException("合同内容已更新，请重新阅读当前版本后再签署");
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
        List<RemoteRiskDisposition> orderedDispositions = sortedDispositions(result);
        if ("FAIL".equals(result.getProcessStatus()) || "FAIL".equals(result.getRiskResult())) {
            apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            copyRiskToApply(apply, version, result);
            applyMapper.updateById(apply);
            return;
        }
        if ("REJECT".equals(result.getRiskResult()) && Boolean.TRUE.equals(result.getFinalFlag())) {
            rejectApplication(apply, version, result, orderedDispositions, "VERSIONED_RISK_FINAL_REJECT");
            return;
        }
        if (!"PASS".equals(result.getRiskResult()) || !Boolean.TRUE.equals(result.getFinalFlag())) {
            if (hasDisposition(orderedDispositions, "STEP_UP")) {
                handleStepUpDisposition(apply, version, result, orderedDispositions);
                return;
            }
            recordManualReviewDispositions(apply, result, orderedDispositions);
            copyRiskToApply(apply, version, result);
            apply.setProcessStatus(ProcessStatusEnum.PROCESSING.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            if ("MANUAL".equals(result.getRiskResult()) || hasDisposition(orderedDispositions, "MANUAL_REVIEW")) {
                apply.setRiskReasonSummary(StringUtils.substring("MANUAL_REVIEW:" + reason(result), 0, 1000));
            }
            applyMapper.updateById(apply);
            return;
        }
        List<String> dispositions = dispositionCodes(result);
        if (dispositions.contains("REJECT")) {
            rejectApplication(apply, version, result, orderedDispositions, "VERSIONED_RISK_DISPOSITION_REJECT");
            return;
        }
        if (dispositions.contains("STEP_UP")) {
            handleStepUpDisposition(apply, version, result, orderedDispositions);
            return;
        }
        CreditProduct product = productMapper.selectById(apply.getProductId());
        CreditProductRiskConfig riskConfig = productRiskConfigService == null ? null
            : productRiskConfigService.resolveActive(apply.getProductId(), LocalDateTime.now());
        RiskSuggestionResolution resolution = null;
        BigDecimal amount;
        BigDecimal rate;
        Integer term;
        if (riskConfig != null) {
            BigDecimal monthlyIncome = financeMapper == null ? null : financeMapper.sumMonthlyIncome(apply.getApplyId());
            resolution = suggestionValidator.resolve(apply, product, riskConfig, result, false, monthlyIncome);
            if (!resolution.passed()) {
                blockOffer(apply, version, result, resolution.getError(), orderedDispositions);
                return;
            }
            amount = resolution.getFinalAmount();
            term = resolution.getFinalTerm();
            rate = resolution.getFinalRate();
        } else {
            amount = result.effectiveSuggestAmount() != null ? result.effectiveSuggestAmount() : apply.getApplyAmount();
            rate = result.effectiveSuggestRate() != null ? result.effectiveSuggestRate()
                : product == null ? null : product.getInterestRate();
            term = apply.getApplyTerm();
            String invalid = suggestionValidator.validate(apply, product, result, amount, term, rate, false);
            if (invalid != null) {
                blockOffer(apply, version, result, invalid, orderedDispositions);
                return;
            }
        }
        try {
            GangDowngrade downgrade = applyGangDowngrade(result, apply, product, amount, term);
            amount = downgrade.amount();
            term = downgrade.term();
            CreditApprovedOffer offer = createOffer(apply, version, product, result, amount, term, rate, resolution);
            recordOfferDispositionReceipts(apply, version, result, orderedDispositions, offer, product,
                amount, term, rate);
        } catch (RuntimeException exception) {
            String message = StringUtils.blankToDefault(exception.getMessage(), "授信处置执行失败");
            version.setStatus(BLOCKED);
            version.setRiskReasonSummary(message);
            versionMapper.updateById(version);
            copyRiskToApply(apply, version, result);
            apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            apply.setRiskReasonSummary(message);
            applyMapper.updateById(apply);
            recordDispositionFailure(apply, result, orderedDispositions, "授信处置执行失败:" + message);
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

    private List<String> dispositionCodes(RiskResult result) {
        if (result == null) {
            return List.of();
        }
        List<String> codes = result.dispositionCodes();
        if (codes != null && !codes.isEmpty()) {
            return codes;
        }
        return StringUtils.isBlank(result.getRiskResult()) ? List.of() : List.of(result.getRiskResult());
    }

    private String dispositionLabel(List<String> dispositions) {
        return dispositions.isEmpty() ? "PASS" : String.join(",", dispositions);
    }

    private static final Set<String> GRANT_OFFER_DISPOSITIONS = Set.of(
        "APPROVE_LOW_AMOUNT", "REDUCE_LIMIT", "SHORTEN_TERM", "DELAY", "GANG_DOWNGRADE",
        "ADJUST_DOWN_PAYMENT", "DOWN_PAYMENT_ADJUST", "ADJUST_DOWNPAYMENT", "OBSERVE");

    private List<RemoteRiskDisposition> sortedDispositions(RiskResult result) {
        if (result == null || result.getDispositions() == null) {
            return List.of();
        }
        List<RemoteRiskDisposition> sorted = new ArrayList<>();
        for (RemoteRiskDisposition disposition : result.getDispositions()) {
            if (disposition != null && StringUtils.isNotBlank(disposition.getCode())) {
                sorted.add(disposition);
            }
        }
        sorted.sort(Comparator.comparingInt(item ->
            item.getPriority() == null ? Integer.MAX_VALUE : item.getPriority()));
        return sorted;
    }

    private RemoteRiskDisposition findDisposition(List<RemoteRiskDisposition> dispositions, String code) {
        if (dispositions == null) {
            return null;
        }
        for (RemoteRiskDisposition disposition : dispositions) {
            if (disposition != null && code.equals(disposition.getCode())) {
                return disposition;
            }
        }
        return null;
    }

    private boolean hasDisposition(List<RemoteRiskDisposition> dispositions, String code) {
        return findDisposition(dispositions, code) != null;
    }

    private RemoteRiskDisposition syntheticDisposition(String code, int priority, String description,
                                                       RiskResult result) {
        RemoteRiskDisposition disposition = new RemoteRiskDisposition();
        disposition.setCode(code);
        disposition.setPriority(priority);
        disposition.setDescription(description);
        disposition.setReasonCode(result != null && result.getReasons() != null && !result.getReasons().isEmpty()
            ? result.getReasons().getFirst() : code);
        return disposition;
    }

    private FraudDispositionReceiptService.ReceiptCommand receiptCommand(CreditApply apply, RiskResult result,
                                                                          RemoteRiskDisposition disposition,
                                                                          String status, String reason) {
        FraudDispositionReceiptService.ReceiptCommand command =
            new FraudDispositionReceiptService.ReceiptCommand();
        command.setApplyId(apply.getApplyId());
        command.setApplyNo(apply.getApplyNo());
        command.setDecisionId(result.getDecisionId());
        command.setRiskResult(result.getRiskResult());
        command.setFinalFlag(result.getFinalFlag());
        command.setDisposition(disposition);
        command.setStatus(status);
        command.setReason(reason);
        return command;
    }

    private void persistReceipt(FraudDispositionReceiptService.ReceiptCommand command) {
        if (dispositionReceiptService == null || command == null) {
            return;
        }
        dispositionReceiptService.record(command);
    }

    private void rejectApplication(CreditApply apply, CreditApplyVersion version, RiskResult result,
                                   List<RemoteRiskDisposition> dispositions, String action) {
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
            action, "risk-system", result.getEventId());
        RemoteRiskDisposition reject = findDisposition(dispositions, "REJECT");
        if (reject == null) {
            reject = syntheticDisposition("REJECT", 1, "风险最终拒绝", result);
        }
        FraudDispositionReceiptService.ReceiptCommand command = receiptCommand(apply, result, reject,
            FraudDispositionReceiptService.STATUS_SUCCESS, null);
        Map<String, Object> structured = new LinkedHashMap<>();
        structured.put("state", "REJECTED");
        structured.put("riskResult", result.getRiskResult());
        structured.put("reasonCodes", result.getReasons() == null ? List.of() : result.getReasons());
        command.setStructuredResult(structured);
        persistReceipt(command);
    }

    private void handleStepUpDisposition(CreditApply apply, CreditApplyVersion version, RiskResult result,
                                         List<RemoteRiskDisposition> dispositions) {
        if (stepUpMapper == null) {
            String message = "加验指令执行失败:风险加验服务未配置";
            recordDispositionFailure(apply, result, dispositions, message);
            markDispositionRecovery(apply, version, result, message);
            return;
        }
        try {
            routeStepUp(apply, version, result, dispositionCodes(result));
        } catch (RuntimeException exception) {
            String message = "加验指令执行失败:"
                + StringUtils.blankToDefault(exception.getMessage(), "加验服务异常");
            recordDispositionFailure(apply, result, dispositions, message);
            markDispositionRecovery(apply, version, result, message);
            return;
        }
        RemoteRiskDisposition stepUp = findDisposition(dispositions, "STEP_UP");
        if (stepUp != null) {
            FraudDispositionReceiptService.ReceiptCommand command = receiptCommand(apply, result, stepUp,
                FraudDispositionReceiptService.STATUS_SUCCESS, null);
            command.setRequiredVerifications(stepUp.getRequiredVerifications() == null
                ? new ArrayList<>() : new ArrayList<>(stepUp.getRequiredVerifications()));
            Map<String, Object> structured = new LinkedHashMap<>();
            structured.put("state", PENDING_STEP_UP);
            structured.put("verificationTypes", stepUp.getRequiredVerifications() == null
                ? List.of() : stepUp.getRequiredVerifications());
            structured.put("dispositions", dispositionCodes(result));
            command.setStructuredResult(structured);
            persistReceipt(command);
        }
        for (RemoteRiskDisposition disposition : dispositions) {
            if (disposition == null || "STEP_UP".equals(disposition.getCode())) {
                continue;
            }
            if ("GANG_DOWNGRADE".equals(disposition.getCode())) {
                FraudDispositionReceiptService.ReceiptCommand command = receiptCommand(apply, result, disposition,
                    FraudDispositionReceiptService.STATUS_SUCCESS, null);
                Map<String, Object> structured = new LinkedHashMap<>();
                structured.put("state", "PENDING_CHALLENGE");
                structured.put("parameters", disposition.getParameters() == null
                    ? Map.of() : disposition.getParameters());
                command.setStructuredResult(structured);
                persistReceipt(command);
            } else if ("MANUAL_REVIEW".equals(disposition.getCode())) {
                FraudDispositionReceiptService.ReceiptCommand command = receiptCommand(apply, result, disposition,
                    FraudDispositionReceiptService.STATUS_PROCESSING, "待加验完成后人工复核");
                command.setStructuredResult(Map.of("state", "AWAITING_STEP_UP_COMPLETION"));
                persistReceipt(command);
            } else if (!"REJECT".equals(disposition.getCode())) {
                FraudDispositionReceiptService.ReceiptCommand command = receiptCommand(apply, result, disposition,
                    FraudDispositionReceiptService.STATUS_PROCESSING, "加验完成后重评执行");
                command.setStructuredResult(Map.of("state", "DEFERRED_AFTER_STEP_UP"));
                persistReceipt(command);
            }
        }
    }

    private void markDispositionRecovery(CreditApply apply, CreditApplyVersion version, RiskResult result,
                                         String message) {
        copyRiskToApply(apply, version, result);
        apply.setProcessStatus(ProcessStatusEnum.PROCESSING.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        apply.setRiskReasonSummary(StringUtils.substring("DISPOSITION_RECOVERY:" + message, 0, 1000));
        applyMapper.updateById(apply);
    }

    private void recordDispositionFailure(CreditApply apply, RiskResult result,
                                          List<RemoteRiskDisposition> dispositions, String reason) {
        if (result == null) {
            return;
        }
        List<RemoteRiskDisposition> targets = dispositions == null ? List.of() : dispositions;
        if (targets.isEmpty()) {
            String code = result.primaryDispositionCode();
            if (StringUtils.isBlank(code) || "PASS".equals(code)) {
                return;
            }
            targets = List.of(syntheticDisposition(code, 1, "授信处置执行", result));
        }
        for (RemoteRiskDisposition disposition : targets) {
            FraudDispositionReceiptService.ReceiptCommand command = receiptCommand(apply, result, disposition,
                FraudDispositionReceiptService.STATUS_FAILED, reason);
            Map<String, Object> structured = new LinkedHashMap<>();
            structured.put("state", "RECOVERY_REQUIRED");
            structured.put("outcome", "FAILED");
            structured.put("riskResult", result.getRiskResult());
            structured.put("reasonCodes", result.getReasons() == null ? List.of() : result.getReasons());
            command.setStructuredResult(structured);
            persistReceipt(command);
        }
    }

    private void recordManualReviewDispositions(CreditApply apply, RiskResult result,
                                                List<RemoteRiskDisposition> dispositions) {
        boolean recordedManualReview = false;
        for (RemoteRiskDisposition disposition : dispositions) {
            if (disposition == null || StringUtils.isBlank(disposition.getCode())) {
                continue;
            }
            String code = disposition.getCode();
            if ("MANUAL_REVIEW".equals(code)) {
                recordedManualReview = true;
                FraudDispositionReceiptService.ReceiptCommand command = receiptCommand(apply, result, disposition,
                    FraudDispositionReceiptService.STATUS_SUCCESS, null);
                Map<String, Object> structured = new LinkedHashMap<>();
                structured.put("state", "PENDING_MANUAL_REVIEW");
                structured.put("reasonCodes", result.getReasons() == null ? List.of() : result.getReasons());
                command.setStructuredResult(structured);
                persistReceipt(command);
            } else if (!"STEP_UP".equals(code) && !"REJECT".equals(code)) {
                FraudDispositionReceiptService.ReceiptCommand command = receiptCommand(apply, result, disposition,
                    FraudDispositionReceiptService.STATUS_PROCESSING, "等待人工复核后执行");
                command.setStructuredResult(Map.of("state", "AWAITING_MANUAL_REVIEW"));
                persistReceipt(command);
            }
        }
        if (!recordedManualReview && "MANUAL".equals(result.getRiskResult())) {
            RemoteRiskDisposition manual = syntheticDisposition("MANUAL_REVIEW", 10, "转人工复核", result);
            FraudDispositionReceiptService.ReceiptCommand command = receiptCommand(apply, result, manual,
                FraudDispositionReceiptService.STATUS_SUCCESS, null);
            Map<String, Object> structured = new LinkedHashMap<>();
            structured.put("state", "PENDING_MANUAL_REVIEW");
            structured.put("reasonCodes", result.getReasons() == null ? List.of() : result.getReasons());
            command.setStructuredResult(structured);
            persistReceipt(command);
        }
    }

    private void recordOfferDispositionReceipts(CreditApply apply, CreditApplyVersion version, RiskResult result,
                                                List<RemoteRiskDisposition> dispositions, CreditApprovedOffer offer,
                                                CreditProduct product, BigDecimal amount, Integer term,
                                                BigDecimal rate) {
        if (dispositions == null || dispositions.isEmpty()) {
            return;
        }
        BigDecimal previousAmount = apply.getApplyAmount();
        Integer previousTerm = apply.getApplyTerm();
        BigDecimal previousRate = product == null ? null : product.getInterestRate();
        for (RemoteRiskDisposition disposition : dispositions) {
            if (disposition == null || StringUtils.isBlank(disposition.getCode())) {
                continue;
            }
            String code = disposition.getCode();
            if (!GRANT_OFFER_DISPOSITIONS.contains(code)) {
                if ("REJECT".equals(code) || "STEP_UP".equals(code) || "MANUAL_REVIEW".equals(code)) {
                    continue;
                }
                FraudDispositionReceiptService.ReceiptCommand skipped = receiptCommand(apply, result, disposition,
                    FraudDispositionReceiptService.STATUS_PROCESSING, "授信阶段仅登记处置");
                skipped.setStructuredResult(Map.of("state", "REGISTERED_ONLY"));
                persistReceipt(skipped);
                continue;
            }
            FraudDispositionReceiptService.ReceiptCommand command = receiptCommand(apply, result, disposition,
                FraudDispositionReceiptService.STATUS_SUCCESS, null);
            command.setPreviousAmount(previousAmount);
            command.setAdjustedAmount(amount);
            command.setPreviousTerm(previousTerm);
            command.setAdjustedTerm(term);
            command.setPreviousRate(previousRate);
            command.setAdjustedRate(rate);
            command.setLineChangeType(code);
            if ("DELAY".equals(code)) {
                command.setEarliestDisburseTime(offer.getEarliestDisburseTime() != null
                    ? offer.getEarliestDisburseTime() : result.effectiveEarliestDisburseTime());
            }
            Map<String, Object> structured = new LinkedHashMap<>();
            structured.put("offerId", offer.getOfferId());
            structured.put("offerNo", offer.getOfferNo());
            structured.put("offerVersion", offer.getOfferVersion());
            structured.put("versionStatus", version.getStatus());
            structured.put("dispositionCode", offer.getDispositionCode());
            structured.put("trialFlag", offer.getTrialFlag());
            if (offer.getEarliestDisburseTime() != null) {
                structured.put("earliestDisburseTime", offer.getEarliestDisburseTime().toString());
            }
            if ("GANG_DOWNGRADE".equals(code)) {
                structured.put("gangDowngrade", true);
                structured.put("parameters", disposition.getParameters() == null
                    ? Map.of() : disposition.getParameters());
            }
            command.setStructuredResult(structured);
            persistReceipt(command);
        }
    }

    private GangDowngrade applyGangDowngrade(RiskResult result, CreditApply apply, CreditProduct product,
                                             BigDecimal amount, Integer term) {
        RemoteRiskDisposition gang = findDisposition(sortedDispositions(result), "GANG_DOWNGRADE");
        if (gang == null) {
            return new GangDowngrade(amount, term);
        }
        Map<String, Object> parameters = gang.getParameters() == null ? Map.of() : gang.getParameters();
        BigDecimal adjustedAmount = amount;
        BigDecimal ratio = decimalValue(parameters.get("amountRatio"));
        if (ratio != null && ratio.signum() > 0 && apply.getApplyAmount() != null) {
            BigDecimal capped = apply.getApplyAmount().multiply(ratio).setScale(2, RoundingMode.HALF_UP);
            if (capped.compareTo(adjustedAmount) < 0) {
                adjustedAmount = capped;
            }
        }
        BigDecimal capAmount = decimalValue(parameters.get("amount"));
        if (capAmount != null && capAmount.signum() > 0 && capAmount.compareTo(adjustedAmount) < 0) {
            adjustedAmount = capAmount;
        }
        Integer adjustedTerm = term;
        Integer maxTerm = integerValue(parameters.get("maxTerm") != null
            ? parameters.get("maxTerm") : parameters.get("term"));
        if (maxTerm != null && maxTerm > 0 && (adjustedTerm == null || maxTerm < adjustedTerm)) {
            adjustedTerm = maxTerm;
        }
        if (adjustedAmount == null || adjustedAmount.signum() <= 0 || adjustedTerm == null || adjustedTerm <= 0) {
            throw new ServiceException("整团降级参数非法");
        }
        if (product != null) {
            if (product.getMinAmount() != null && adjustedAmount.compareTo(product.getMinAmount()) < 0
                || product.getMaxAmount() != null && adjustedAmount.compareTo(product.getMaxAmount()) > 0) {
                throw new ServiceException("整团降级后额度不符合产品约束");
            }
            if (product.getMinTerm() != null && adjustedTerm < product.getMinTerm()
                || product.getMaxTerm() != null && adjustedTerm > product.getMaxTerm()) {
                throw new ServiceException("整团降级后期限不符合产品约束");
            }
        }
        return new GangDowngrade(adjustedAmount, adjustedTerm);
    }

    private BigDecimal decimalValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private Integer integerValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private record GangDowngrade(BigDecimal amount, Integer term) {
    }

    private void routeStepUp(CreditApply apply, CreditApplyVersion version, RiskResult result,
                             List<String> dispositions) {
        LocalDateTime now = LocalDateTime.now();
        List<String> verificationTypes = new ArrayList<>();
        Integer attemptLimit = 3;
        LocalDateTime earliestDisburseTime = result.effectiveEarliestDisburseTime();
        LocalDateTime expireTime = now.plusHours(24);
        if (result.getDispositions() != null) {
            for (com.folypay.risk.api.domain.RemoteRiskDisposition disposition : result.getDispositions()) {
                if (disposition == null || !"STEP_UP".equals(disposition.getCode())) {
                    continue;
                }
                if (disposition.getRequiredVerifications() != null) {
                    for (String type : disposition.getRequiredVerifications()) {
                        if (StringUtils.isNotBlank(type) && !verificationTypes.contains(type)) {
                            verificationTypes.add(type);
                        }
                    }
                }
                if (disposition.getParameters() != null) {
                    Object limit = disposition.getParameters().get("attemptLimit");
                    if (limit != null) {
                        try {
                            attemptLimit = Integer.parseInt(limit.toString());
                        } catch (NumberFormatException ignored) {
                            // 保持默认尝试次数
                        }
                    }
                    Object expire = disposition.getParameters().get("expireTime");
                    if (expire != null) {
                        try {
                            expireTime = LocalDateTime.parse(expire.toString());
                        } catch (RuntimeException ignored) {
                            // 保持默认过期时间
                        }
                    }
                }
            }
        }
        if (verificationTypes.isEmpty()) {
            verificationTypes.add("FACE_MATCH");
        }
        List<String> created = new ArrayList<>();
        if (stepUpMapper != null) {
            for (String verificationType : verificationTypes) {
                String requestId = "SUP-" + result.getDecisionId() + "-" + apply.getApplyId() + "-" + verificationType;
                CreditRiskStepUp existing = stepUpMapper.selectByRequestId(requestId);
                if (existing != null) {
                    created.add(verificationType);
                    continue;
                }
                CreditRiskStepUp stepUp = new CreditRiskStepUp();
                stepUp.setStepUpId(IdWorker.getId());
                stepUp.setStepUpNo("SU-" + stepUp.getStepUpId());
                stepUp.setRequestId(requestId);
                stepUp.setDecisionId(result.getDecisionId());
                stepUp.setApplyId(apply.getApplyId());
                stepUp.setCustomerId(apply.getCustomerId());
                stepUp.setRiskDispositionCode("STEP_UP");
                stepUp.setVerificationType(verificationType);
                stepUp.setAttemptLimit(attemptLimit);
                stepUp.setAttemptCount(0);
                stepUp.setStepUpStatus("PENDING");
                stepUp.setRequiredFlag("Y");
                stepUp.setEarliestDisburseTime(earliestDisburseTime);
                stepUp.setExpireTime(expireTime);
                stepUp.setResultJson(jsonMapper.writeValueAsString(java.util.Map.of(
                    "decisionId", result.getDecisionId(), "dispositions", dispositions)));
                stepUp.setCreateTime(now);
                stepUp.setUpdateTime(now);
                stepUp.setDelFlag("0");
                try {
                    stepUpMapper.insert(stepUp);
                } catch (DuplicateKeyException ignored) {
                    // 幂等重放不重复建单
                }
                created.add(verificationType);
            }
        }
        version.setStatus(PENDING_STEP_UP);
        versionMapper.updateById(version);
        copyRiskToApply(apply, version, result);
        apply.setProcessStatus(ProcessStatusEnum.PROCESSING.getCode());
        apply.setBizStatus(GrantBizStatusEnum.PENDING_STEP_UP.getCode());
        apply.setRiskReasonSummary(StringUtils.substring("STEP_UP:" + String.join(",", verificationTypes)
            + ";" + reason(result), 0, 1000));
        applyMapper.updateById(apply);
        record(apply, ProcessStatusEnum.PROCESSING.getCode(), ProcessStatusEnum.PROCESSING.getCode(),
            GrantBizStatusEnum.APPLYING.getCode(), GrantBizStatusEnum.PENDING_STEP_UP.getCode(),
            "RISK_STEP_UP_REQUIRED", "risk-system", result.getEventId());
    }

    private void blockOffer(CreditApply apply, CreditApplyVersion version, RiskResult result, String invalid,
                            List<RemoteRiskDisposition> dispositions) {
        version.setStatus(BLOCKED);
        version.setRiskReasonSummary(invalid);
        versionMapper.updateById(version);
        copyRiskToApply(apply, version, result);
        apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        apply.setRiskReasonSummary(invalid);
        applyMapper.updateById(apply);
        recordDispositionFailure(apply, result, dispositions, "授信处置校验失败:" + invalid);
    }

    private CreditApprovedOffer createOffer(CreditApply apply, CreditApplyVersion version, CreditProduct product,
                                            RiskResult risk, BigDecimal amount, Integer term, BigDecimal rate) {
        return createOffer(apply, version, product, risk, amount, term, rate, null);
    }

    private CreditApprovedOffer createOffer(CreditApply apply, CreditApplyVersion version, CreditProduct product,
                                            RiskResult risk, BigDecimal amount, Integer term, BigDecimal rate,
                                            RiskSuggestionResolution resolution) {
        Instant issuedAt = offerLifecycle.now();
        LocalDateTime now = LocalDateTime.ofInstant(issuedAt, java.time.ZoneId.systemDefault());
        java.time.ZoneId offerZone = offerLifecycle.businessZone();
        LocalDateTime validUntil = offerLifecycle.confirmationDeadline(issuedAt);
        List<String> dispositions = dispositionCodes(risk);
        LocalDateTime earliestDisburseTime = risk.effectiveEarliestDisburseTime();
        if (resolution != null && resolution.getEarliestDisburseTime() != null) {
            earliestDisburseTime = resolution.getEarliestDisburseTime();
        }
        boolean delayed = dispositions.contains("DELAY");
        if (delayed && earliestDisburseTime == null) {
            throw new ServiceException("延迟放款处置缺少最早放款时间");
        }
        if (earliestDisburseTime != null && earliestDisburseTime.isAfter(now)) {
            Instant minimumValidUntil = earliestDisburseTime.atZone(java.time.ZoneId.systemDefault()).toInstant()
                .plus(offerLifecycle.confirmationValidity());
            if (validUntil.atZone(offerZone).toInstant().isBefore(minimumValidUntil)) {
                validUntil = LocalDateTime.ofInstant(minimumValidUntil, offerZone);
            }
        }
        validUntil = offerLifecycle.capToProductExpiry(validUntil, product.getExpireDate(), offerZone);
        if (!validUntil.atZone(offerZone).toInstant().isAfter(issuedAt)) {
            throw new ServiceException("授信产品已过期,不能生成可接受方案");
        }
        LoanContract previewContract = new LoanContract();
        previewContract.setPrincipal(amount);
        previewContract.setLoanTerm(term);
        previewContract.setInterestRate(rate);
        previewContract.setRepayMethod(product.getRepayMethod());
        previewContract.setDisburseTime(now);
        boolean resolutionPlanMatches = resolution != null && resolution.getRepayPlanResult() != null
            && resolution.getFinalAmount() != null && resolution.getFinalAmount().compareTo(amount) == 0
            && Objects.equals(resolution.getFinalTerm(), term);
        RepayPlanResult calculated = resolutionPlanMatches
            ? resolution.getRepayPlanResult()
            : repayPlanEngine.generate(previewContract, product.getTaxRate(), product.getFeeRate());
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
        contract.setCatRate(calculated.getCatRate() != null ? calculated.getCatRate() : product.getCatRate());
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
        offer.setValidUntilZone(offerZone.getId());
        boolean trial = dispositions.contains("APPROVE_LOW_AMOUNT");
        boolean reduced = dispositions.contains("REDUCE_LIMIT");
        boolean shortened = dispositions.contains("SHORTEN_TERM");
        boolean downPaymentAdjusted = dispositions.contains("ADJUST_DOWN_PAYMENT")
            || dispositions.contains("DOWN_PAYMENT_ADJUST") || dispositions.contains("ADJUST_DOWNPAYMENT");
        String versionStatus = OFFERED;
        GrantBizStatusEnum applyStatus = GrantBizStatusEnum.APPROVED_PENDING;
        String action = "VERSIONED_OFFER_READY";
        if (delayed && earliestDisburseTime != null && earliestDisburseTime.isAfter(now)) {
            versionStatus = DELAYED;
            applyStatus = GrantBizStatusEnum.DELAYED;
            action = "VERSIONED_OFFER_DELAYED";
        } else if (trial) {
            versionStatus = TRIAL_OFFERED;
            applyStatus = GrantBizStatusEnum.TRIAL_PENDING;
            action = "VERSIONED_OFFER_TRIAL";
        } else if (reduced) {
            versionStatus = REDUCED_OFFERED;
            applyStatus = GrantBizStatusEnum.REDUCED_PENDING;
            action = "VERSIONED_OFFER_REDUCED";
        } else if (shortened) {
            versionStatus = SHORTENED_OFFERED;
            applyStatus = GrantBizStatusEnum.SHORTENED_PENDING;
            action = "VERSIONED_OFFER_SHORTENED";
        } else if (downPaymentAdjusted) {
            versionStatus = DOWN_PAYMENT_OFFERED;
            applyStatus = GrantBizStatusEnum.DOWN_PAYMENT_PENDING;
            action = "VERSIONED_OFFER_DOWN_PAYMENT";
        }
        offer.setContractId(contract.getContractId());
        offer.setContractVersion(version.getVersionNo());
        offer.setRiskGrade(resolution != null ? resolution.getRiskGrade() : risk.effectiveRiskGrade());
        offer.setDispositionCode(resolution != null ? resolution.getDispositionCode()
            : StringUtils.blankToDefault(risk.primaryDispositionCode(), risk.getRiskResult()));
        offer.setRiskDecisionId(risk.getDecisionId());
        offer.setRiskSuggestAmount(resolution != null ? resolution.getSuggestAmount() : risk.getSuggestAmount());
        offer.setRiskSuggestTerm(resolution != null ? resolution.getSuggestTerm() : version.getRiskSuggestTerm());
        offer.setRiskSuggestRate(resolution != null ? resolution.getSuggestRate() : risk.getRate());
        offer.setCustomerMessageKey(resolution != null ? resolution.getCustomerMessageKey()
            : StringUtils.blankToDefault(risk.customerMessageKey(), "CREDIT_RESULT_" + offer.getDispositionCode()));
        offer.setRiskConfigId(resolution == null ? null : resolution.getRiskConfigId());
        offer.setRiskConfigVersion(resolution == null ? null : resolution.getRiskConfigVersion());
        offer.setCatRate(calculated.getCatRate() != null ? calculated.getCatRate() : product.getCatRate());
        offer.setCatCalcVersion(resolution != null ? resolution.getCatCalcVersion() : "CAT_V1");
        offer.setEarliestDisburseTime(earliestDisburseTime);
        offer.setTrialFlag(trial || (resolution != null && "Y".equals(resolution.getSaleTrialFlag())) ? "Y" : "N");
        offer.setDownPaymentAmount(resolution == null ? null : resolution.getDownPaymentAmount());
        offer.setDownPaymentRate(resolution == null ? null : resolution.getDownPaymentRate());
        offer.setCreateTime(now);
        offerMapper.insert(offer);
        version.setStatus(versionStatus);
        versionMapper.updateById(version);
        copyRiskToApply(apply, version, risk);
        apply.setApproveAmount(amount);
        apply.setApproveTerm(term);
        apply.setApproveRate(rate);
        apply.setApproveTime(now);
        apply.setApprover("risk-system");
        apply.setApproveOpinion("版本化风控核准方案:" + dispositionLabel(dispositions));
        String toProcess = applyStatus == GrantBizStatusEnum.DELAYED ? ProcessStatusEnum.PROCESSING.getCode()
            : ProcessStatusEnum.SUCCESS.getCode();
        apply.setProcessStatus(toProcess);
        apply.setBizStatus(applyStatus.getCode());
        applyMapper.updateById(apply);
        record(apply, ProcessStatusEnum.PROCESSING.getCode(), toProcess,
            GrantBizStatusEnum.APPLYING.getCode(), applyStatus.getCode(),
            action, "risk-system", risk.getEventId());
        return offer;
    }

    private BigDecimal originalApprovedAmount(CreditApply apply, CreditApprovedOffer offer) {
        if (apply != null && apply.getApproveAmount() != null) {
            return apply.getApproveAmount();
        }
        if (offer != null && offer.getRiskSuggestAmount() != null) {
            return offer.getRiskSuggestAmount();
        }
        return offer == null ? null : offer.getApprovedAmount();
    }

    private Integer originalApprovedTerm(CreditApply apply, CreditApprovedOffer offer) {
        if (apply != null && apply.getApproveTerm() != null) {
            return apply.getApproveTerm();
        }
        if (offer != null && offer.getRiskSuggestTerm() != null) {
            return offer.getRiskSuggestTerm();
        }
        return offer == null ? null : offer.getTerm();
    }

    private RemoteInstallmentPlanVo toPlan(CreditApprovedOffer offer, Instant now) {
        RemoteInstallmentPlanVo plan = new RemoteInstallmentPlanVo();
        plan.setPlanId(offer.getOfferNo());
        plan.setPlanVersion(offer.getOfferVersion());
        plan.setStatus(planStatus(offer, now));
        plan.setAmount(offer.getApprovedAmount());
        plan.setTerm(offer.getTerm());
        plan.setInterestRate(offer.getInterestRate());
        plan.setFeeAmount(offer.getFeeAmount());
        plan.setTaxAmount(offer.getTaxAmount());
        plan.setTotalAmount(offer.getTotalAmount());
        plan.setCurrency(offer.getCurrency());
        plan.setExpireTime(offerLifecycle.activeDeadline(offer));
        plan.setExpireAt(offerLifecycle.currentDeadline(offer));
        plan.setConfirmBefore(offerLifecycle.confirmationDeadlineOf(offer));
        plan.setSignBefore(offerLifecycle.signingDeadlineOf(offer));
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
        version.setRiskSuggestAmount(result.effectiveSuggestAmount());
        version.setRiskSuggestTerm(result.suggestTerm() != null ? result.suggestTerm() : apply.getApplyTerm());
        version.setRiskSuggestRate(result.effectiveSuggestRate());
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

    /** 方案选择命令按目标方案版本保持唯一，回执仍返回其所属授信合同信息。 */
    private RemoteCreditActionVo offerSelectReceipt(CreditInstallmentCommand command, CreditApprovedOffer offer) {
        RemoteCreditActionVo result = receipt(command, "OFFER_SELECT");
        result.setContractId(offer.getContractId());
        result.setContractVersion(offer.getContractVersion());
        return result;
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
        return offerLifecycle.isExpired(offer, offerLifecycle.now());
    }

    private String effectiveOfferStatus(CreditApprovedOffer offer) {
        return offerLifecycle.effectiveStatus(offer, offerLifecycle.now());
    }

    private String planStatus(CreditApprovedOffer offer, Instant now) {
        String status = offerLifecycle.effectiveStatus(offer, now);
        return OFFER_ACTIVE.equals(status) ? "AVAILABLE" : status;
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
            if (PENDING_STEP_UP.equals(version == null ? null : version.getStatus())) {
                return "STEP_UP";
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

    private String renewHash(RemoteCreditOfferRenewBo request) {
        return sha256(OFFER_RENEW_COMMAND + "|" + request.getRequestId() + "|" + request.getActorType() + "|"
            + request.getCustomerUserId() + "|" + request.getMallOrderNo() + "|" + request.getCreditApplyNo()
            + "|" + request.getOfferId() + "|" + request.getOfferVersion());
    }

    private String signHash(RemoteCreditOfferSignBo request) {
        return sha256(OFFER_SIGN_COMMAND + "|" + request.getRequestId() + "|" + request.getActorType() + "|"
            + request.getCustomerUserId() + "|" + request.getMallOrderNo() + "|" + request.getCreditApplyNo()
            + "|" + request.getOfferId() + "|" + request.getOfferVersion() + "|" + request.getContractId()
            + "|" + request.getContractVersion() + "|" + request.getEvidenceResourceRef() + "|"
            + request.getEvidenceSha256() + "|" + request.getContractReadConfirmed() + "|"
            + request.getContractContentSha256());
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
            || request.getEvidenceSha256() == null || !request.getEvidenceSha256().matches("[a-fA-F0-9]{64}")
            || !Boolean.TRUE.equals(request.getContractReadConfirmed())
            || request.getContractContentSha256() == null || !request.getContractContentSha256().matches("[a-fA-F0-9]{64}")) {
            throw new ServiceException("合同签署的版本、合同或证据不完整");
        }
    }

    private void validateRenew(RemoteCreditOfferRenewBo request) {
        if (request == null || StringUtils.isBlank(request.getRequestId())
            || StringUtils.isBlank(request.getActorType()) || request.getCustomerUserId() == null
            || StringUtils.isBlank(request.getMallOrderNo()) || StringUtils.isBlank(request.getCreditApplyNo())
            || request.getOfferId() == null || request.getOfferVersion() == null) {
            throw new ServiceException("方案重新获取要素不完整");
        }
    }

    private LocalDateTime signingDeadlineFor(CreditApprovedOffer offer, Instant confirmedAt) {
        CreditProduct product = productMapper.selectById(offer.getProductId());
        if (product == null) {
            throw new ServiceException("授信产品不存在，不能确认方案");
        }
        return offerLifecycle.signingDeadline(confirmedAt, product.getExpireDate(), offerLifecycle.zoneOf(offer));
    }

    private boolean isRenewEligible(CreditApply apply, CreditApplyVersion version, CreditApprovedOffer offer) {
        return isRenewEligible(apply, version, offer, offerLifecycle.now());
    }

    private boolean isRenewEligible(CreditApply apply, CreditApplyVersion version, CreditApprovedOffer offer,
                                    Instant now) {
        if (apply == null || version == null || offer == null
            || !Objects.equals(version.getVersionId(), offer.getVersionId())
            || !Objects.equals(version.getVersionNo(), offer.getVersionNo())
            || !("CONFIRMED".equals(version.getStatus()) || CONFIRMABLE_STATUSES.contains(version.getStatus()))
            || !"Y".equals(version.getRiskFinalFlag()) || !"PASS".equals(version.getRiskResult())
            || OFFER_SIGNED.equals(offer.getStatus()) || offer.getSignedAt() != null
            || offer.getReplacedAt() != null || downPaymentSucceeded(apply)) {
            return false;
        }
        CreditProduct product = productMapper.selectById(offer.getProductId());
        if (product == null) {
            return false;
        }
        return product.getExpireDate() == null || product.getExpireDate()
            .atZone(java.time.ZoneId.systemDefault()).toInstant().isAfter(now);
    }

    private CreditApprovedOffer nextOffer(CreditApprovedOffer source, CreditProduct product, Instant renewedAt,
                                          LocalDateTime now) {
        java.time.ZoneId offerZone = offerLifecycle.businessZone();
        LocalDateTime validUntil = offerLifecycle.capToProductExpiry(
            offerLifecycle.confirmationDeadline(renewedAt), product.getExpireDate(), offerZone);
        if (!validUntil.atZone(offerZone).toInstant().isAfter(renewedAt)) {
            throw new ServiceException("授信产品已过期,不能重新生成方案");
        }
        CreditApprovedOffer highest = offerMapper.lambda().eq(CreditApprovedOffer::getApplyId, source.getApplyId())
            .orderByDesc(CreditApprovedOffer::getOfferVersion, CreditApprovedOffer::getOfferId)
            .last("limit 1").one();
        int nextVersion = (highest == null ? source.getOfferVersion() : highest.getOfferVersion()) + 1;
        CreditApprovedOffer target = new CreditApprovedOffer();
        target.setOfferId(IdWorker.getId());
        target.setOfferNo("OF" + target.getOfferId());
        target.setApplyId(source.getApplyId());
        target.setVersionId(source.getVersionId());
        target.setVersionNo(source.getVersionNo());
        target.setOfferVersion(nextVersion);
        target.setCustomerId(source.getCustomerId());
        target.setProductId(source.getProductId());
        target.setMallOrderNo(source.getMallOrderNo());
        target.setApprovedAmount(source.getApprovedAmount());
        target.setTerm(source.getTerm());
        target.setInterestRate(source.getInterestRate());
        target.setFeeAmount(source.getFeeAmount());
        target.setTaxAmount(source.getTaxAmount());
        target.setTotalAmount(source.getTotalAmount());
        target.setCurrency(source.getCurrency());
        target.setRepaymentPreviewJson(source.getRepaymentPreviewJson());
        target.setStatus(OFFER_ACTIVE);
        target.setValidUntil(validUntil);
        target.setValidUntilZone(offerZone.getId());
        target.setContractId(source.getContractId());
        target.setContractVersion(source.getContractVersion());
        target.setRiskGrade(source.getRiskGrade());
        target.setDispositionCode(source.getDispositionCode());
        target.setRiskDecisionId(source.getRiskDecisionId());
        target.setRiskSuggestAmount(source.getRiskSuggestAmount());
        target.setRiskSuggestTerm(source.getRiskSuggestTerm());
        target.setRiskSuggestRate(source.getRiskSuggestRate());
        target.setCustomerMessageKey(source.getCustomerMessageKey());
        target.setRiskConfigId(source.getRiskConfigId());
        target.setRiskConfigVersion(source.getRiskConfigVersion());
        target.setCatRate(source.getCatRate());
        target.setCatCalcVersion(source.getCatCalcVersion());
        target.setEarliestDisburseTime(source.getEarliestDisburseTime());
        target.setTrialFlag(source.getTrialFlag());
        target.setDownPaymentAmount(source.getDownPaymentAmount());
        target.setDownPaymentRate(source.getDownPaymentRate());
        target.setCreateTime(now);
        return target;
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
