package com.folypay.credit.service.impl;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.RemoteIdentityOcrFieldVo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;
import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.core.identity.IdentityEvidenceStorage;
import com.folypay.credit.core.identity.IdentityMockSwitch;
import com.folypay.credit.core.identity.IdentityProviderResult;
import com.folypay.credit.core.identity.IdentityVerificationProvider;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditCustomerConsent;
import com.folypay.credit.domain.CreditIdentityVerification;
import com.folypay.credit.domain.CreditIdentityVerificationResult;
import com.folypay.credit.enums.ConsentMethodEnum;
import com.folypay.credit.enums.CustomerBizStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditIdentityVerificationMapper;
import com.folypay.credit.mapper.CreditIdentityVerificationResultMapper;
import com.folypay.credit.service.CreditRiskStepUpService;
import com.folypay.credit.service.IIdentityVerificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** 身份验证应用服务，技术状态与KYC业务结论严格分离。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IdentityVerificationServiceImpl implements IIdentityVerificationService {

    private static final Set<String> TYPES = Set.of("OCR", "LIVENESS", "FACE_MATCH");
    private static final Set<String> PROVIDER_STATUSES = Set.of(
        "PROCESSING", "PASS", "REJECT", "TECHNICAL_FAILURE", "EXPIRED");
    private static final Duration MAX_URL_TTL = Duration.ofMinutes(15);

    private final CreditApplyMapper applyMapper;
    private final CreditCustomerMapper customerMapper;
    private final CreditCustomerConsentMapper consentMapper;
    private final CreditIdentityVerificationMapper verificationMapper;
    private final CreditIdentityVerificationResultMapper resultMapper;
    private final CreditIdentityProperties properties;
    private final IdentityMockSwitch identityMockSwitch;
    private final List<IdentityVerificationProvider> providers;
    private final IdentityEvidenceStorage evidenceStorage;
    private final JsonMapper jsonMapper;
    private final PlatformTransactionManager transactionManager;

    @Autowired(required = false)
    private CreditRiskStepUpService riskStepUpService;

    @Override
    public RemoteIdentityVerificationVo start(RemoteIdentityVerificationBo request) {
        boolean mockEnabled = request != null && identityMockSwitch.enabled();
        validateRequest(request, mockEnabled);
        CreditApply apply = requireApply(request.getMallOrderNo(), request.getCreditApplyNo(), request.getCustomerId());
        requireLatestConsent(apply.getApplyId());
        String requestHash = requestHash(request);
        CreditIdentityVerification ownedExisting = findOwnedRequest(request.getMallOrderNo(), request.getCreditApplyNo(),
            request.getCustomerId(), request.getVerificationRequestId());
        if (ownedExisting != null) {
            requireSameRequest(ownedExisting, requestHash);
            return toVo(ownedExisting, true);
        }
        IdentityVerificationProvider provider = resolveStartProvider(mockEnabled);
        StartOutcome outcome;
        try {
            outcome = transaction().execute(status -> createAttempt(request, apply, provider, requestHash));
        } catch (DuplicateKeyException exception) {
            outcome = null;
        }
        if (outcome == null || outcome.duplicated()) {
            CreditIdentityVerification existing = requireOwnedRequest(request.getMallOrderNo(), request.getCreditApplyNo(),
                request.getCustomerId(), request.getVerificationRequestId());
            requireSameRequest(existing, requestHash);
            return toVo(existing, true);
        }

        IdentityProviderResult providerResult;
        try {
            providerResult = provider.start(request);
        } catch (RuntimeException exception) {
            providerResult = technicalFailure("PROVIDER_START_FAILED");
        }
        IdentityProviderResult observed = providerResult;
        CreditIdentityVerification saved = transaction().execute(status ->
            applyProviderResult(request.getVerificationRequestId(), observed, "PROVIDER_START"));
        RemoteIdentityVerificationVo vo = toVo(saved, false);
        if ("PROCESSING".equals(saved.getStatus())) {
            vo.setActionUrl(observed.getActionUrl());
        }
        return vo;
    }

    @Override
    public RemoteIdentityVerificationVo query(String mallOrderNo, String creditApplyNo, Long customerId,
                                              String verificationRequestId) {
        CreditIdentityVerification verification = findOwnedRequest(mallOrderNo, creditApplyNo, customerId,
            verificationRequestId);
        return verification == null ? null : toVo(verification, false);
    }

    @Override
    public RemoteIdentityVerificationVo recover(String mallOrderNo, String creditApplyNo, Long customerId,
                                                String verificationRequestId) {
        CreditIdentityVerification verification = findOwnedRequest(mallOrderNo, creditApplyNo, customerId,
            verificationRequestId);
        if (verification == null) {
            return null;
        }
        if (!"PROCESSING".equals(verification.getStatus()) && !"TECHNICAL_FAILURE".equals(verification.getStatus())) {
            return toVo(verification, false);
        }
        IdentityVerificationProvider provider = resolveProvider(verification.getProvider());
        IdentityProviderResult result;
        try {
            result = provider.query(verification);
        } catch (RuntimeException exception) {
            result = technicalFailure("PROVIDER_QUERY_FAILED");
        }
        IdentityProviderResult observed = result;
        CreditIdentityVerification saved = transaction().execute(status ->
            applyProviderResult(verificationRequestId, observed, "PROVIDER_QUERY"));
        return toVo(saved, false);
    }

    @Override
    public RemoteIdentityVerificationVo reviewManual(String mallOrderNo, String creditApplyNo, Long customerId,
                                                     String verificationRequestId, boolean approved,
                                                     String reviewer, String reason) {
        if (StringUtils.isBlank(reviewer)) {
            throw new ServiceException("人工复核人不能为空");
        }
        CreditIdentityVerification saved = transaction().execute(status -> {
            CreditIdentityVerification verification = requireOwnedRequest(mallOrderNo, creditApplyNo, customerId,
                verificationRequestId);
            if (!"PENDING_REVIEW".equals(verification.getStatus())
                || !"Y".equals(verification.getValidFlag())) {
                throw new ServiceException("当前验证不允许人工复核");
            }
            return applyManualReview(verification, approved, reviewer, reason, "MANUAL_REVIEW_REJECT");
        });
        return toVo(saved, false);
    }

    @Override
    public RemoteIdentityVerificationVo reviewOcr(String mallOrderNo, String creditApplyNo, Long customerId,
                                                  String verificationRequestId, boolean approved,
                                                  String reviewer, String reason) {
        if (StringUtils.isBlank(reviewer)) {
            throw new ServiceException("人工核对人不能为空");
        }
        CreditIdentityVerification saved = transaction().execute(status -> {
            CreditIdentityVerification verification = requireOwnedRequest(mallOrderNo, creditApplyNo, customerId,
                verificationRequestId);
            if (!"OCR".equals(verification.getVerificationType()) || !"PENDING_REVIEW".equals(verification.getStatus())
                || !"Y".equals(verification.getValidFlag())) {
                throw new ServiceException("当前验证不允许人工核对");
            }
            return applyManualReview(verification, approved, reviewer, reason, "OCR_MANUAL_REJECT");
        });
        return toVo(saved, false);
    }

    private CreditIdentityVerification applyManualReview(CreditIdentityVerification verification, boolean approved,
                                                         String reviewer, String reason, String rejectCode) {
        verification.setStatus(approved ? "PASS" : "REJECT");
        verification.setManualReviewStatus(approved ? "PASS" : "FAIL");
        verification.setManualReviewer(reviewer);
        verification.setManualReviewReason(reason);
        verification.setManualReviewTime(LocalDateTime.now());
        verification.setCompletedTime(verification.getManualReviewTime());
        verification.setFailureCode(approved ? null : rejectCode);
        updateAndAppend(verification, "MANUAL_REVIEW", reviewer, reason);
        updateKycStatus(verification.getApplyId());
        notifyStepUp(verification, "MANUAL_REVIEW", reviewer, verification.getManualReviewTime());
        return verification;
    }

    @Override
    public List<RemoteIdentityVerificationVo> listHistory(String mallOrderNo, String creditApplyNo, Long customerId) {
        CreditApply apply = requireApply(mallOrderNo, creditApplyNo, customerId);
        return verificationMapper.lambda().eq(CreditIdentityVerification::getApplyId, apply.getApplyId())
            .orderByAsc(CreditIdentityVerification::getVerificationId).list().stream()
            .map(item -> toVo(item, false)).toList();
    }

    @Override
    public String createEvidenceTemporaryUrl(String mallOrderNo, String creditApplyNo, Long customerId,
                                             String verificationRequestId, boolean sensitivePermissionGranted) {
        if (!sensitivePermissionGranted) {
            throw new ServiceException("无身份验证原始影像访问权限");
        }
        CreditIdentityVerification verification = requireOwnedRequest(mallOrderNo, creditApplyNo, customerId,
            verificationRequestId);
        LocalDateTime retainUntil = verification.getEvidenceRetainUntil();
        if (retainUntil == null || !retainUntil.isAfter(LocalDateTime.now())) {
            throw new ServiceException("身份验证证据已超过保留期限");
        }
        Duration remaining = Duration.between(LocalDateTime.now(), retainUntil);
        Duration ttl = properties.getEvidenceUrlTtl();
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new ServiceException("身份证据URL有效期配置不合法");
        }
        ttl = min(ttl, min(remaining, MAX_URL_TTL));
        return evidenceStorage.createTemporaryUrl(verification.getEvidenceResourceRef(), ttl);
    }

    @Override
    public String currentKycStatus(Long applyId) {
        List<CreditIdentityVerification> active = activeRequired(applyId);
        return deriveKycStatus(active);
    }

    private StartOutcome createAttempt(RemoteIdentityVerificationBo request, CreditApply apply,
                                       IdentityVerificationProvider provider, String requestHash) {
        CreditIdentityVerification existing = verificationMapper.lambda().eq(CreditIdentityVerification
            ::getVerificationRequestId, request.getVerificationRequestId()).one();
        if (existing != null) {
            requireSameRequest(existing, requestHash);
            return new StartOutcome(existing, true);
        }
        boolean documentChanged = false;
        if ("OCR".equals(request.getVerificationType())) {
            CreditIdentityVerification activeOcr = activeOfType(apply.getApplyId(), "OCR");
            documentChanged = activeOcr != null && !Objects.equals(activeOcr.getDocumentHash(), request.getDocumentHash());
        }
        LocalDateTime now = LocalDateTime.now();
        String documentHash = request.getDocumentHash();
        if (!"OCR".equals(request.getVerificationType())) {
            CreditIdentityVerification document = activeOfType(apply.getApplyId(), "OCR");
            if (document != null && StringUtils.isNotBlank(document.getDocumentHash())) {
                documentHash = document.getDocumentHash();
            } else if (StringUtils.isBlank(documentHash)) {
                throw new ServiceException("当前申请缺少有效证件资料，不能发起后续身份验证");
            }
        }
        Long verificationId = IdWorker.getId();
        CreditRiskStepUpService.StepUpAttempt stepUpAttempt = riskStepUpService == null ? null
            : riskStepUpService.prepareAttempt(apply, request, verificationId);
        invalidateAttempts(apply.getApplyId(), request.getVerificationType(), documentChanged,
            request.getVerificationRequestId());

        CreditIdentityVerification verification = new CreditIdentityVerification();
        verification.setVerificationId(verificationId);
        verification.setVerificationRequestId(request.getVerificationRequestId());
        verification.setApplyId(apply.getApplyId());
        verification.setCreditApplyNo(apply.getApplyNo());
        verification.setMallOrderNo(apply.getMallOrderNo());
        verification.setCustomerId(apply.getCustomerId());
        if (stepUpAttempt != null) {
            verification.setDecisionId(stepUpAttempt.decisionId());
            verification.setStepUpId(stepUpAttempt.stepUpId());
            verification.setAttemptLimit(stepUpAttempt.attemptLimit());
            verification.setAttemptNo(stepUpAttempt.attemptNo());
        }
        verification.setVerificationType(request.getVerificationType());
        verification.setRequestHash(requestHash);
        verification.setProvider(provider.providerCode());
        verification.setStatus("PROCESSING");
        verification.setRequiredFlag(properties.getRequiredVerificationTypes().contains(request.getVerificationType()));
        verification.setValidFlag("Y");
        verification.setActiveKey(apply.getApplyId() + ":" + request.getVerificationType());
        verification.setDocumentHash(documentHash);
        verification.setEvidenceResourceRef(request.getEvidenceResourceRef());
        verification.setEvidenceSha256(request.getEvidenceSha256());
        verification.setEvidenceRetainUntil(now.plus(properties.getEvidenceRetention()));
        verification.setManualReviewStatus("OCR".equals(request.getVerificationType()) ? "PENDING" : "NOT_REQUIRED");
        verification.setCreateTime(now);
        verification.setVersion(0);
        verificationMapper.insert(verification);
        updateKycStatus(apply.getApplyId());
        return new StartOutcome(verification, false);
    }

    private void invalidateAttempts(Long applyId, String type, boolean allTypes, String newRequestId) {
        List<CreditIdentityVerification> active = verificationMapper.lambda()
            .eq(CreditIdentityVerification::getApplyId, applyId)
            .eq(CreditIdentityVerification::getValidFlag, "Y").list();
        for (CreditIdentityVerification old : active) {
            if (!allTypes && !type.equals(old.getVerificationType())) {
                continue;
            }
            old.setValidFlag("N");
            old.setActiveKey(null);
            old.setInvalidatedBy(newRequestId);
            old.setInvalidatedTime(LocalDateTime.now());
            updateAndAppend(old, "INVALIDATED", "system", " invalidated_by=" + newRequestId);
        }
    }

    private CreditIdentityVerification applyProviderResult(String requestId, IdentityProviderResult result,
                                                           String observationType) {
        if (result == null) {
            result = technicalFailure("EMPTY_PROVIDER_RESPONSE");
        }
        CreditIdentityVerification verification = verificationMapper.lambda()
            .eq(CreditIdentityVerification::getVerificationRequestId, requestId).one();
        if (verification == null) {
            throw new ServiceException("身份验证请求不存在");
        }
        if (!"Y".equals(verification.getValidFlag()) || isFinal(verification.getStatus())) {
            return verification;
        }
        normalizeResult(verification, result);
        verification.setProviderRequestId(result.getProviderRequestId());
        if (StringUtils.isNotBlank(result.getRawResponseRef())
            && (!isControlledRawRef(result.getRawResponseRef()) || !isSha256(result.getRawResponseSha256()))) {
            verification.setStatus("TECHNICAL_FAILURE");
            result.setFailureCode("PROVIDER_EVIDENCE_UNCONTROLLED");
            result.setRawResponseRef(null);
            result.setRawResponseSha256(null);
        }
        if (("PASS".equals(verification.getStatus()) || "PENDING_REVIEW".equals(verification.getStatus()))
            && StringUtils.isBlank(result.getProviderRequestId())) {
            verification.setStatus("TECHNICAL_FAILURE");
            result.setFailureCode("PROVIDER_REQUEST_ID_MISSING");
        }
        if (StringUtils.isNotBlank(result.getCaptureResourceRef())
            && (!isControlledRawRef(result.getCaptureResourceRef()) || !isSha256(result.getCaptureSha256()))) {
            verification.setStatus("TECHNICAL_FAILURE");
            result.setFailureCode("PROVIDER_CAPTURE_UNCONTROLLED");
            result.setCaptureResourceRef(null);
            result.setCaptureSha256(null);
        }
        verification.setRawResponseRef(result.getRawResponseRef());
        verification.setRawResponseSha256(result.getRawResponseSha256());
        if ("LIVENESS".equals(verification.getVerificationType())) {
            verification.setCaptureResourceRef(result.getCaptureResourceRef());
            verification.setCaptureSha256(result.getCaptureSha256());
        }
        verification.setScore(result.getScore());
        verification.setProviderVersion(verification.getProviderVersion() == null
            ? resolveProvider(verification.getProvider()).providerVersion() : verification.getProviderVersion());
        verification.setExpireTime(result.getExpireTime());
        verification.setFailureCode(safeFailureCode(result.getFailureCode()));
        if ("OCR".equals(verification.getVerificationType())) {
            verification.setOcrFieldsJson(jsonMapper.writeValueAsString(
                result.getOcrFields() == null ? List.of() : result.getOcrFields()));
        }
        if (isFinal(verification.getStatus())) {
            verification.setCompletedTime(LocalDateTime.now());
        }
        updateAndAppend(verification, observationType, "provider", null);
        updateKycStatus(verification.getApplyId());
        notifyStepUp(verification, observationType, "provider",
            verification.getCompletedTime() != null ? verification.getCompletedTime() : LocalDateTime.now());
        return verification;
    }

    private void normalizeResult(CreditIdentityVerification verification, IdentityProviderResult result) {
        String providerStatus = result.getStatus() == null ? "TECHNICAL_FAILURE"
            : result.getStatus().toUpperCase(Locale.ROOT);
        if (!PROVIDER_STATUSES.contains(providerStatus)) {
            providerStatus = "TECHNICAL_FAILURE";
            result.setFailureCode("UNKNOWN_PROVIDER_STATUS");
        }
        if ("PROCESSING".equals(providerStatus) && result.getExpireTime() != null
            && !result.getExpireTime().isAfter(LocalDateTime.now())) {
            providerStatus = "EXPIRED";
        }
        String type = verification.getVerificationType();
        BigDecimal threshold = threshold(type);
        verification.setThreshold(threshold);
        verification.setThresholdVersion(properties.getThresholdVersion());
        if ("PASS".equals(providerStatus) && ("FACE_MATCH".equals(type) || "LIVENESS".equals(type))
            && !result.isProviderDecided()) {
            if (threshold == null || StringUtils.isBlank(properties.getThresholdVersion()) || result.getScore() == null) {
                providerStatus = "TECHNICAL_FAILURE";
                result.setFailureCode("THRESHOLD_EVIDENCE_MISSING");
            } else {
                int compare = result.getScore().compareTo(threshold);
                BigDecimal margin = boundaryMargin(type);
                if (compare < 0) {
                    providerStatus = "REJECT";
                } else if (margin != null && margin.compareTo(BigDecimal.ZERO) > 0
                    && result.getScore().compareTo(threshold.add(margin)) < 0) {
                    providerStatus = "PENDING_REVIEW";
                    verification.setManualReviewStatus("PENDING");
                } else {
                    providerStatus = "PASS";
                }
            }
        }
        if ("OCR".equals(type)) {
            if ("PASS".equals(providerStatus) && !hasReliableFields(result.getOcrFields())) {
                providerStatus = "REJECT";
                result.setFailureCode("OCR_FIELD_MISSING");
            } else if ("PASS".equals(providerStatus)) {
                if ("MOCK".equalsIgnoreCase(verification.getProvider()) && result.isProviderDecided()) {
                    verification.setManualReviewStatus("PASS");
                    verification.setManualReviewer("MOCK");
                    verification.setManualReviewTime(LocalDateTime.now());
                    verification.setManualReviewReason("MOCK_PROVIDER_AUTO_APPROVED");
                } else {
                    providerStatus = "PENDING_REVIEW";
                    verification.setManualReviewStatus("PENDING");
                }
            }
        }
        result.setStatus(providerStatus);
        verification.setStatus(providerStatus);
    }

    private boolean hasReliableFields(List<RemoteIdentityOcrFieldVo> fields) {
        if (fields == null || fields.isEmpty()) {
            return false;
        }
        return fields.stream().filter(Objects::nonNull).anyMatch(field -> StringUtils.isNotBlank(field.getFieldName())
            && StringUtils.isNotBlank(field.getFieldValue())
            && (field.getConfidence() == null || field.getConfidence().compareTo(BigDecimal.ZERO) >= 0
                && field.getConfidence().compareTo(BigDecimal.ONE) <= 0));
    }

    private BigDecimal threshold(String type) {
        if ("FACE_MATCH".equals(type)) {
            return properties.getFaceThreshold();
        }
        if ("LIVENESS".equals(type)) {
            return properties.getLivenessThreshold();
        }
        return null;
    }

    private BigDecimal boundaryMargin(String type) {
        if ("FACE_MATCH".equals(type)) {
            return properties.getFaceBoundaryMargin();
        }
        if ("LIVENESS".equals(type)) {
            return properties.getLivenessBoundaryMargin();
        }
        return BigDecimal.ZERO;
    }

    private void notifyStepUp(CreditIdentityVerification verification, String observationType, String operator,
                              LocalDateTime resultTime) {
        if (riskStepUpService == null || verification.getStepUpId() == null) {
            return;
        }
        riskStepUpService.onVerificationResult(verification, observationType, operator, resultTime);
    }

    private void updateAndAppend(CreditIdentityVerification verification, String observationType,
                                 String operator, String reason) {
        if (verificationMapper.updateById(verification) != 1) {
            throw new ServiceException("身份验证请求已并发更新，请按原请求号恢复");
        }
        CreditIdentityVerificationResult history = new CreditIdentityVerificationResult();
        history.setResultId(IdWorker.getId());
        history.setVerificationRequestId(verification.getVerificationRequestId());
        history.setApplyId(verification.getApplyId());
        history.setObservationType(observationType);
        history.setStatus(verification.getStatus());
        history.setProvider(verification.getProvider());
        history.setProviderRequestId(verification.getProviderRequestId());
        history.setScore(verification.getScore());
        history.setThreshold(verification.getThreshold());
        history.setThresholdVersion(verification.getThresholdVersion());
        history.setProviderVersion(verification.getProviderVersion());
        history.setOcrFieldsJson(verification.getOcrFieldsJson());
        history.setRawResponseRef(verification.getRawResponseRef());
        history.setRawResponseSha256(verification.getRawResponseSha256());
        history.setFailureCode(verification.getFailureCode());
        history.setOperatorName(operator);
        history.setReason(reason);
        resultMapper.insert(history);
    }

    /** 独立事务调用点；子类离线故障测试可模拟本地KYC保存失败。 */
    protected void updateKycStatus(Long applyId) {
        String status = currentKycStatus(applyId);
        LambdaUpdateWrapper<CreditCustomer> update = Wrappers.<CreditCustomer>lambdaUpdate()
            .eq(CreditCustomer::getApplyId, applyId)
            .set(CreditCustomer::getProcessStatus, status)
            .set(CreditCustomer::getKycLevel, "PASS".equals(status) ? "VERIFIED" : "PENDING")
            .set(CreditCustomer::getKycCompletedTime, "PASS".equals(status) ? LocalDateTime.now() : null);
        if ("PASS".equals(status)) {
            update.setSql("biz_status = case when biz_status is null or biz_status = '"
                + CustomerBizStatusEnum.POTENTIAL.getCode() + "' then '"
                + CustomerBizStatusEnum.NORMAL.getCode() + "' else biz_status end");
        }
        customerMapper.update(null, update);
    }

    private List<CreditIdentityVerification> activeRequired(Long applyId) {
        return verificationMapper.lambda().eq(CreditIdentityVerification::getApplyId, applyId)
            .eq(CreditIdentityVerification::getRequiredFlag, true)
            .eq(CreditIdentityVerification::getValidFlag, "Y").list();
    }

    private String deriveKycStatus(List<CreditIdentityVerification> active) {
        if (properties.getRequiredVerificationTypes().isEmpty()) {
            return "PENDING";
        }
        for (String status : List.of("REJECT", "TECHNICAL_FAILURE", "EXPIRED")) {
            if (active.stream().anyMatch(item -> status.equals(item.getStatus()))) {
                return status;
            }
        }
        for (String type : properties.getRequiredVerificationTypes()) {
            CreditIdentityVerification current = active.stream()
                .filter(item -> type.equals(item.getVerificationType())).findFirst().orElse(null);
            if (current == null) {
                return "PENDING";
            }
            if (!"PASS".equals(current.getStatus())) {
                return "PROCESSING";
            }
        }
        return "PASS";
    }

    private CreditIdentityVerification activeOfType(Long applyId, String type) {
        return verificationMapper.lambda().eq(CreditIdentityVerification::getApplyId, applyId)
            .eq(CreditIdentityVerification::getVerificationType, type)
            .eq(CreditIdentityVerification::getValidFlag, "Y").one();
    }

    private IdentityVerificationProvider resolveProvider(String configured) {
        if (StringUtils.isBlank(configured)) {
            throw new ServiceException("未配置身份验证供应商，拒绝启用验证");
        }
        List<IdentityVerificationProvider> selected = providers.stream()
            .filter(item -> item.providerCode().equalsIgnoreCase(configured)).toList();
        if (selected.size() != 1) {
            throw new ServiceException("身份验证供应商未启用或配置互斥");
        }
        return selected.get(0);
    }

    private IdentityVerificationProvider resolveStartProvider(boolean mockEnabled) {
        if (mockEnabled) {
            return resolveProvider("MOCK");
        }
        if ("MOCK".equalsIgnoreCase(properties.getProvider())) {
            throw new ServiceException("身份验证Mock未在系统参数中开启");
        }
        return resolveProvider(properties.getProvider());
    }

    private void requireLatestConsent(Long applyId) {
        CreditCustomerConsent consent = consentMapper.lambda().eq(CreditCustomerConsent::getApplyId, applyId)
            .eq(CreditCustomerConsent::getConsentType, properties.getRequiredConsentType())
            .orderByDesc(CreditCustomerConsent::getId).list().stream().findFirst().orElse(null);
        if (consent == null || consent.getRevokedTime() != null || StringUtils.isBlank(consent.getEvidence())
            || !ConsentMethodEnum.satisfies(consent.getConsentMethod(), ConsentMethodEnum.EXPRESS.getCode())) {
            throw new ServiceException("身份验证授权不存在、已撤回或证据无效");
        }
    }

    private CreditApply requireApply(String mallOrderNo, String creditApplyNo, Long customerId) {
        CreditApply apply = applyMapper.lambda().eq(CreditApply::getApplyNo, creditApplyNo)
            .eq(CreditApply::getMallOrderNo, mallOrderNo).eq(CreditApply::getCustomerId, customerId).one();
        if (apply == null) {
            throw new ServiceException("授信申请或客户归属不匹配");
        }
        return apply;
    }

    private CreditIdentityVerification requireOwnedRequest(String mallOrderNo, String creditApplyNo, Long customerId,
                                                           String requestId) {
        CreditIdentityVerification result = findOwnedRequest(mallOrderNo, creditApplyNo, customerId, requestId);
        if (result == null) {
            throw new ServiceException("身份验证请求或客户归属不匹配");
        }
        return result;
    }

    private CreditIdentityVerification findOwnedRequest(String mallOrderNo, String creditApplyNo, Long customerId,
                                                        String requestId) {
        return verificationMapper.lambda().eq(CreditIdentityVerification::getVerificationRequestId, requestId)
            .eq(CreditIdentityVerification::getMallOrderNo, mallOrderNo)
            .eq(CreditIdentityVerification::getCreditApplyNo, creditApplyNo)
            .eq(CreditIdentityVerification::getCustomerId, customerId).one();
    }

    private void requireSameRequest(CreditIdentityVerification existing, String requestHash) {
        if (!Objects.equals(existing.getRequestHash(), requestHash)) {
            throw new ServiceException("相同验证请求号的请求要素不一致");
        }
    }

    private void validateRequest(RemoteIdentityVerificationBo request, boolean mockEnabled) {
        if (request == null || StringUtils.isBlank(request.getVerificationRequestId())
            || StringUtils.isBlank(request.getMallOrderNo()) || StringUtils.isBlank(request.getCreditApplyNo())
            || request.getCustomerId() == null || !TYPES.contains(request.getVerificationType())) {
            throw new ServiceException("身份验证请求要素不完整或类型不合法");
        }
        if ("OCR".equals(request.getVerificationType())) {
            validateHash(request.getEvidenceSha256(), "影像哈希");
            validateHash(request.getDocumentHash(), "证件指纹");
        }
        String ref = request.getEvidenceResourceRef();
        if ("OCR".equals(request.getVerificationType())
            || ("FACE_MATCH".equals(request.getVerificationType()) && !mockEnabled)) {
            validateHash(request.getEvidenceSha256(), "影像哈希");
            if (StringUtils.isBlank(ref) || !ref.matches("oss://credit/identity/[A-Za-z0-9/_\\-.]+")
                || ref.contains("..")) {
                throw new ServiceException("身份影像必须为受控common-oss引用");
            }
        }
        if (properties.getEvidenceRetention() == null || properties.getEvidenceRetention().isNegative()
            || properties.getEvidenceRetention().isZero()) {
            throw new ServiceException("身份证据保留期限配置不合法");
        }
    }

    private void validateHash(String value, String label) {
        if (!isSha256(value)) {
            throw new ServiceException(label + "必须为SHA-256");
        }
    }

    private boolean isSha256(String value) {
        return value != null && value.matches("(?i)[0-9a-f]{64}");
    }

    private boolean isControlledRawRef(String value) {
        return value.matches("oss://credit/identity/[A-Za-z0-9/_\\-.]+") && !value.contains("..");
    }

    private String requestHash(RemoteIdentityVerificationBo request) {
        return DigestUtil.sha256Hex(String.join("|", request.getVerificationRequestId(), request.getMallOrderNo(),
            request.getCreditApplyNo(), String.valueOf(request.getCustomerId()), request.getVerificationType(),
            request.getEvidenceResourceRef(), request.getEvidenceSha256(), request.getDocumentHash(),
            String.valueOf(request.getDecisionId()), String.valueOf(request.getStepUpId())));
    }

    private RemoteIdentityVerificationVo toVo(CreditIdentityVerification verification, boolean duplicated) {
        RemoteIdentityVerificationVo vo = new RemoteIdentityVerificationVo();
        vo.setVerificationRequestId(verification.getVerificationRequestId());
        vo.setMallOrderNo(verification.getMallOrderNo());
        vo.setCreditApplyNo(verification.getCreditApplyNo());
        vo.setCustomerId(verification.getCustomerId());
        vo.setVerificationType(verification.getVerificationType());
        vo.setDecisionId(verification.getDecisionId());
        vo.setStepUpId(verification.getStepUpId());
        vo.setAttemptLimit(verification.getAttemptLimit());
        vo.setAttemptNo(verification.getAttemptNo());
        vo.setStatus(verification.getStatus());
        vo.setProvider(verification.getProvider());
        vo.setProviderRequestId(verification.getProviderRequestId());
        vo.setScore(verification.getScore());
        vo.setThreshold(verification.getThreshold());
        vo.setThresholdVersion(verification.getThresholdVersion());
        vo.setProviderVersion(verification.getProviderVersion());
        vo.setManualReviewStatus(verification.getManualReviewStatus());
        vo.setValidFlag(verification.getValidFlag());
        vo.setDuplicated(duplicated);
        vo.setKycStatus(currentKycStatus(verification.getApplyId()));
        vo.setFailureCode(verification.getFailureCode());
        vo.setExpireTime(verification.getExpireTime());
        vo.setCompletedTime(verification.getCompletedTime());
        vo.setVersion(verification.getVersion());
        vo.setCaptureResourceRef(verification.getCaptureResourceRef());
        vo.setCaptureSha256(verification.getCaptureSha256());
        if (StringUtils.isNotBlank(verification.getOcrFieldsJson())) {
            vo.setOcrFields(new ArrayList<>(jsonMapper.readValue(verification.getOcrFieldsJson(),
                new TypeReference<List<RemoteIdentityOcrFieldVo>>() { })));
        }
        return vo;
    }

    private IdentityProviderResult technicalFailure(String code) {
        IdentityProviderResult result = new IdentityProviderResult();
        result.setStatus("TECHNICAL_FAILURE");
        result.setFailureCode(code);
        return result;
    }

    private String safeFailureCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        String normalized = code.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_\\-]", "");
        return normalized.isEmpty() ? "PROVIDER_ERROR" : normalized.substring(0, Math.min(64, normalized.length()));
    }

    private boolean isFinal(String status) {
        return "PASS".equals(status) || "REJECT".equals(status) || "EXPIRED".equals(status);
    }

    private Duration min(Duration left, Duration right) {
        return left.compareTo(right) <= 0 ? left : right;
    }

    private TransactionTemplate transaction() {
        return new TransactionTemplate(transactionManager);
    }

    private record StartOutcome(CreditIdentityVerification verification, boolean duplicated) {
    }
}
