package com.folypay.credit.service.impl;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.RemoteContractContentVo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditJourneyVo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;
import com.folypay.credit.api.domain.RemoteInstallmentConsentRevokeBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractSignBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractRevisionBo;
import com.folypay.credit.api.domain.RemoteInstallmentPlanConfirmBo;
import com.folypay.credit.api.domain.RemoteInstallmentPlanVo;
import com.folypay.credit.api.domain.RemoteInstallmentSupplementSubmitBo;
import com.folypay.credit.api.domain.RemoteInstallmentSupplementVo;
import com.folypay.credit.api.domain.RemoteRepayPlanVo;
import com.folypay.credit.api.domain.RemoteRepayScheduleVo;
import com.folypay.credit.api.domain.RemoteSupplementEvidence;
import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RepayPlanResult;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.core.contract.MexicanInstallmentContractRenderer;
import com.folypay.credit.core.identity.IdentityEvidenceStorage;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditApprovedOffer;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditCustomerConsent;
import com.folypay.credit.domain.CreditIdentityVerification;
import com.folypay.credit.domain.CreditInstallmentCommand;
import com.folypay.credit.domain.CreditInstallmentSupplement;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditApprovedOfferMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.mapper.CreditIdentityVerificationMapper;
import com.folypay.credit.mapper.CreditInstallmentCommandMapper;
import com.folypay.credit.mapper.CreditInstallmentSupplementMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.ICreditConsentService;
import com.folypay.credit.service.IIdentityVerificationService;
import com.folypay.credit.service.IInstallmentJourneyService;
import com.folypay.risk.api.domain.RemoteRiskSupplementEvidence;
import com.folypay.risk.api.domain.RemoteRiskSupplementResultVo;
import com.folypay.risk.api.domain.RemoteRiskSupplementSubmitBo;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** credit客户旅程投影与方案、合同命令实现。 */
@Service
@RequiredArgsConstructor
public class InstallmentJourneyServiceImpl implements IInstallmentJourneyService {

    private final CreditApplyMapper applyMapper;
    private final CreditContractMapper contractMapper;
    private final CreditIdentityVerificationMapper verificationMapper;
    private final CreditInstallmentCommandMapper commandMapper;
    private final CreditProductMapper productMapper;
    private final CreditCustomerConsentMapper consentMapper;
    private final LoanApplyMapper loanApplyMapper;
    private final LoanContractMapper loanContractMapper;
    private final RepayScheduleMapper repayScheduleMapper;
    private final IIdentityVerificationService identityVerificationService;
    private final ICreditConsentService consentService;
    private final CreditIdentityProperties identityProperties;
    private final RepayPlanEngine repayPlanEngine;
    private final IdentityEvidenceStorage evidenceStorage;
    private final CreditInstallmentSupplementMapper supplementMapper;
    private final JsonMapper jsonMapper;
    private final RiskService riskService;
    private final PlatformTransactionManager transactionManager;
    private final MexicanInstallmentContractRenderer contractRenderer = new MexicanInstallmentContractRenderer();

    @Autowired(required = false)
    private CreditApplyVersionMapper creditApplyVersionMapper;
    @Autowired(required = false)
    private CreditApprovedOfferMapper creditApprovedOfferMapper;
    @Autowired(required = false)
    private CreditCustomerMapper creditCustomerMapper;

    @Override
    public RemoteCreditJourneyVo getJourney(String mallOrderNo, Long customerId) {
        CreditApply apply = applyMapper.lambda().eq(CreditApply::getMallOrderNo, mallOrderNo)
            .eq(CreditApply::getMallUserId, customerId).one();
        if (apply == null) {
            apply = applyMapper.lambda().eq(CreditApply::getMallOrderNo, mallOrderNo)
                .eq(CreditApply::getCustomerId, customerId).one();
        }
        if (apply == null) {
            return null;
        }
        if (apply.getMallUserId() != null) {
            RemoteCreditJourneyVo journey = new RemoteCreditJourneyVo();
            journey.setMallOrderNo(apply.getMallOrderNo());
            journey.setCreditApplyNo(apply.getApplyNo());
            journey.setCustomerId(apply.getMallUserId());
            journey.setCreditCustomerId(apply.getCustomerId());
            journey.setProcessStatus(apply.getProcessStatus());
            journey.setBizStatus(apply.getBizStatus());
            journey.setRiskStatus(apply.getRiskResult() != null ? apply.getRiskResult() : apply.getRiskProcessStatus());
            journey.setQueryTime(LocalDateTime.now());
            return journey;
        }
        RemoteCreditJourneyVo journey = new RemoteCreditJourneyVo();
        journey.setMallOrderNo(apply.getMallOrderNo());
        journey.setCreditApplyNo(apply.getApplyNo());
        journey.setCustomerId(apply.getCustomerId());
        journey.setCreditCustomerId(apply.getCustomerId());
        journey.setProcessStatus(apply.getProcessStatus());
        journey.setBizStatus(apply.getBizStatus());
        journey.setRiskStatus(apply.getRiskResult() != null ? apply.getRiskResult() : apply.getRiskProcessStatus());
        journey.getRequiredSupplements().addAll(currentSupplements(apply));
        String kycStatus = identityVerificationService.currentKycStatus(apply.getApplyId());
        journey.setKycStatus(kycStatus);
        List<RemoteIdentityVerificationVo> history = identityVerificationService.listHistory(mallOrderNo,
            apply.getApplyNo(), customerId);
        journey.setVerifications(history.stream().filter(item -> "Y".equals(item.getValidFlag())).toList());
        journey.getRequiredVerificationTypes().addAll(identityProperties.getRequiredVerificationTypes());
        List<CreditInstallmentCommand> commands = commandMapper.lambda()
            .eq(CreditInstallmentCommand::getApplyId, apply.getApplyId())
            .orderByDesc(CreditInstallmentCommand::getCommandId).list();
        CreditInstallmentCommand revision = latest(commands, "CONTRACT_REVISION");
        long revisionId = revision == null ? 0L : revision.getCommandId();
        CreditInstallmentCommand plan = latestAfter(commands, "PLAN_CONFIRM", revisionId);
        CreditInstallmentCommand sign = latestAfter(commands, "CONTRACT_SIGN", revisionId);
        if (plan != null) {
            journey.setPlanId(plan.getPlanId());
            journey.setPlanVersion(plan.getPlanVersion());
            journey.setPlanStatus(plan.getStatus());
        }
        CreditContract contract = contractMapper.lambda().eq(CreditContract::getApplyId, apply.getApplyId()).one();
        if (contract != null) {
            journey.setContractId(contract.getContractId());
            journey.setContractStatus(revision != null && sign == null ? "REVISION_PENDING" : contract.getProcessStatus());
            journey.setContractVersion(sign != null ? sign.getContractVersion()
                : revision != null ? revision.getContractVersion() : 1);
            journey.setContentResourceRef(controlledContractRef(contract.getFileUrl()));
        }
        if (sign != null) {
            journey.setEvidenceResourceRef(sign.getEvidenceResourceRef());
            journey.setEvidenceSha256(sign.getEvidenceSha256());
            journey.setSignedTime(sign.getCreateTime());
        }
        RemoteInstallmentPlanVo offeredPlan = buildOfferedPlan(apply, plan);
        if (offeredPlan != null) {
            journey.getAvailablePlans().add(offeredPlan);
        }
        fillStepAndActions(journey, apply, kycStatus, plan, sign);
        long changes = verificationMapper.selectCount(Wrappers.lambdaQuery(CreditIdentityVerification.class)
            .eq(CreditIdentityVerification::getApplyId, apply.getApplyId()));
        journey.setVersion(Math.toIntExact(changes + commands.size()));
        journey.setQueryTime(LocalDateTime.now());
        return journey;
    }

    @Override
    public RemoteCreditActionVo confirmPlan(RemoteInstallmentPlanConfirmBo request) {
        validatePlan(request);
        CreditApply apply = requireApply(request.getMallOrderNo(), request.getCreditApplyNo(), request.getCustomerId());
        requireLegacyJourney(apply.getApplyId());
        String requestHash = DigestUtil.sha256Hex(String.join("|", request.getConfirmationRequestId(),
            request.getMallOrderNo(), request.getCreditApplyNo(), String.valueOf(request.getCustomerId()),
            request.getPlanId(), String.valueOf(request.getPlanVersion())));
        try {
            return transaction().execute(status -> {
                CreditInstallmentCommand duplicate = commandMapper.lambda()
                    .eq(CreditInstallmentCommand::getRequestId, request.getConfirmationRequestId()).one();
                if (duplicate != null) {
                    requireSameHash(duplicate, requestHash);
                    return receipt(duplicate);
                }
                List<CreditInstallmentCommand> commands = commandMapper.lambda()
                    .eq(CreditInstallmentCommand::getApplyId, apply.getApplyId())
                    .orderByDesc(CreditInstallmentCommand::getCommandId).list();
                CreditInstallmentCommand revision = latest(commands, "CONTRACT_REVISION");
                long revisionId = revision == null ? 0L : revision.getCommandId();
                int targetContractVersion = revision == null ? 1 : revision.getContractVersion();
                CreditInstallmentCommand samePlan = commands.stream().filter(item ->
                    "PLAN_CONFIRM".equals(item.getCommandType()) && item.getCommandId() > revisionId
                        && Objects.equals(item.getPlanId(), request.getPlanId())
                        && Objects.equals(item.getPlanVersion(), request.getPlanVersion())
                        && Objects.equals(item.getContractVersion(), targetContractVersion)).findFirst().orElse(null);
                if (samePlan != null) {
                    return receipt(samePlan);
                }
                if (!"PASS".equals(identityVerificationService.currentKycStatus(apply.getApplyId()))
                    || !"Y".equals(apply.getRiskFinalFlag()) || !"PASS".equals(apply.getRiskResult())) {
                    throw new ServiceException("KYC或风险最终通过前不能确认方案");
                }
                CreditContract contract = contractMapper.lambda().eq(CreditContract::getApplyId, apply.getApplyId()).one();
                if (contract == null) {
                    throw new ServiceException("授信合同尚未生成，方案不可确认");
                }
                if (latestAfter(commands, "CONTRACT_SIGN", revisionId) != null) {
                    throw new ServiceException("当前合同版本签署后不能普通变更方案");
                }
                RemoteInstallmentPlanVo offered = buildOfferedPlan(apply, null);
                if (offered == null || !offered.getPlanId().equals(request.getPlanId())
                    || !offered.getPlanVersion().equals(request.getPlanVersion()) || "EXPIRED".equals(offered.getStatus())) {
                    throw new ServiceException("方案不存在、版本不一致或已过期");
                }
                CreditInstallmentCommand command = newCommand("PLAN_CONFIRM", request.getConfirmationRequestId(),
                    apply, requestHash);
                command.setPlanId(request.getPlanId());
                command.setPlanVersion(request.getPlanVersion());
                command.setContractVersion(targetContractVersion);
                commandMapper.insert(command);
                return receipt(command);
            });
        } catch (DuplicateKeyException exception) {
            CreditInstallmentCommand duplicate = commandMapper.lambda()
                .eq(CreditInstallmentCommand::getRequestId, request.getConfirmationRequestId()).one();
            if (duplicate == null) {
                throw exception;
            }
            requireSameHash(duplicate, requestHash);
            return receipt(duplicate);
        }
    }

    @Override
    public RemoteCreditActionVo signContract(RemoteInstallmentContractSignBo request) {
        validateSign(request);
        CreditApply apply = requireApply(request.getMallOrderNo(), request.getCreditApplyNo(), request.getCustomerId());
        requireLegacyJourney(apply.getApplyId());
        String requestHash = DigestUtil.sha256Hex(String.join("|", request.getSignRequestId(), request.getMallOrderNo(),
            request.getCreditApplyNo(), String.valueOf(request.getCustomerId()), String.valueOf(request.getContractId()),
            String.valueOf(request.getContractVersion()), request.getEvidenceResourceRef(), request.getEvidenceSha256()));
        try {
            return transaction().execute(status -> {
                CreditInstallmentCommand duplicate = commandMapper.lambda()
                    .eq(CreditInstallmentCommand::getRequestId, request.getSignRequestId()).one();
                if (duplicate != null) {
                    requireSameHash(duplicate, requestHash);
                    return receipt(duplicate);
                }
                CreditInstallmentCommand sameContract = commandMapper.lambda()
                    .eq(CreditInstallmentCommand::getCommandType, "CONTRACT_SIGN")
                    .eq(CreditInstallmentCommand::getContractId, request.getContractId())
                    .eq(CreditInstallmentCommand::getContractVersion, request.getContractVersion()).one();
                if (sameContract != null) {
                    requireOwnedCommand(sameContract, apply);
                    return receipt(sameContract);
                }
                List<CreditInstallmentCommand> commands = commandMapper.lambda()
                    .eq(CreditInstallmentCommand::getApplyId, apply.getApplyId())
                    .orderByDesc(CreditInstallmentCommand::getCommandId).list();
                CreditInstallmentCommand revision = latest(commands, "CONTRACT_REVISION");
                long revisionId = revision == null ? 0L : revision.getCommandId();
                int targetContractVersion = revision == null ? 1 : revision.getContractVersion();
                CreditInstallmentCommand currentPlan = latestAfter(commands, "PLAN_CONFIRM", revisionId);
                if (currentPlan == null || !Objects.equals(currentPlan.getContractVersion(), request.getContractVersion())
                    || targetContractVersion != request.getContractVersion()) {
                    throw new ServiceException("重新确认当前合同版本方案后才能签署");
                }
                CreditContract contract = contractMapper.selectById(request.getContractId());
                if (contract == null || !Objects.equals(contract.getApplyId(), apply.getApplyId())
                    || !Objects.equals(contract.getCustomerId(), apply.getCustomerId())) {
                    throw new ServiceException("合同或客户归属不匹配");
                }
                CreditInstallmentCommand command = newCommand("CONTRACT_SIGN", request.getSignRequestId(), apply,
                    requestHash);
                command.setContractId(request.getContractId());
                command.setContractVersion(request.getContractVersion());
                command.setEvidenceResourceRef(request.getEvidenceResourceRef());
                command.setEvidenceSha256(request.getEvidenceSha256());
                commandMapper.insert(command);
                // 已签事实只追加客户签署命令，不覆盖合同正文、金额或首次签署时间。
                return receipt(command);
            });
        } catch (DuplicateKeyException exception) {
            CreditInstallmentCommand duplicate = commandMapper.lambda()
                .eq(CreditInstallmentCommand::getRequestId, request.getSignRequestId()).one();
            if (duplicate == null) {
                throw exception;
            }
            requireSameHash(duplicate, requestHash);
            return receipt(duplicate);
        }
    }

    @Override
    public RemoteCreditActionVo requestContractRevision(RemoteInstallmentContractRevisionBo request) {
        validateRevision(request);
        CreditApply apply = requireApply(request.getMallOrderNo(), request.getCreditApplyNo(), request.getCustomerId());
        String hash = DigestUtil.sha256Hex(String.join("|", request.getRevisionRequestId(), request.getMallOrderNo(),
            request.getCreditApplyNo(), String.valueOf(request.getCustomerId()), String.valueOf(request.getContractId()),
            String.valueOf(request.getContractVersion()), request.getReason(),
            String.valueOf(request.getEvidenceResourceRef()), String.valueOf(request.getEvidenceSha256())));
        try {
            return transaction().execute(status -> {
                CreditInstallmentCommand duplicate = commandMapper.lambda()
                    .eq(CreditInstallmentCommand::getRequestId, request.getRevisionRequestId()).one();
                CreditContract contract = contractMapper.selectById(request.getContractId());
                if (duplicate != null) {
                    requireSameHash(duplicate, hash);
                    return revisionReceipt(duplicate, controlledContractRef(contract.getFileUrl()));
                }
                if (contract == null || !Objects.equals(contract.getApplyId(), apply.getApplyId())
                    || !Objects.equals(contract.getCustomerId(), apply.getCustomerId())) {
                    throw new ServiceException("合同或客户归属不匹配");
                }
                String contentRef = controlledContractRef(contract.getFileUrl());
                if (contentRef == null) {
                    throw new ServiceException("原合同受控内容引用不存在");
                }
                if ((contract.getExpireDate() != null && !contract.getExpireDate().isAfter(LocalDateTime.now()))
                    || "EXPIRED".equals(contract.getBizStatus()) || "TERMINATED".equals(contract.getBizStatus())
                    || "INVALID".equals(contract.getBizStatus())) {
                    throw new ServiceException("已过期或失效合同不能修订");
                }
                List<CreditInstallmentCommand> commands = commandMapper.lambda()
                    .eq(CreditInstallmentCommand::getApplyId, apply.getApplyId())
                    .orderByDesc(CreditInstallmentCommand::getCommandId).list();
                CreditInstallmentCommand latestSign = latest(commands, "CONTRACT_SIGN");
                CreditInstallmentCommand latestRevision = latest(commands, "CONTRACT_REVISION");
                if (latestSign == null) {
                    throw new ServiceException("未签合同不能修订");
                }
                if (latestRevision != null && latestRevision.getCommandId() > latestSign.getCommandId()) {
                    throw new ServiceException("已有待重签的合同修订版本");
                }
                if (!Objects.equals(latestSign.getContractId(), request.getContractId())
                    || !Objects.equals(latestSign.getContractVersion(), request.getContractVersion())) {
                    throw new ServiceException("当前已签合同版本与修订请求不一致");
                }
                int nextVersion = commands.stream().filter(item -> Objects.equals(item.getContractId(), request.getContractId())
                        && item.getContractVersion() != null).mapToInt(CreditInstallmentCommand::getContractVersion)
                    .max().orElse(request.getContractVersion()) + 1;
                CreditInstallmentCommand command = newCommand("CONTRACT_REVISION", request.getRevisionRequestId(),
                    apply, hash);
                command.setContractId(request.getContractId());
                command.setPreviousContractVersion(request.getContractVersion());
                command.setContractVersion(Math.max(nextVersion, request.getContractVersion() + 1));
                command.setRevisionReason(request.getReason());
                command.setEvidenceResourceRef(request.getEvidenceResourceRef());
                command.setEvidenceSha256(request.getEvidenceSha256());
                command.setStatus("REVISION_PENDING");
                commandMapper.insert(command);
                return revisionReceipt(command, contentRef);
            });
        } catch (DuplicateKeyException exception) {
            CreditInstallmentCommand duplicate = commandMapper.lambda()
                .eq(CreditInstallmentCommand::getRequestId, request.getRevisionRequestId()).one();
            if (duplicate == null) {
                throw exception;
            }
            requireSameHash(duplicate, hash);
            CreditContract contract = contractMapper.selectById(request.getContractId());
            return revisionReceipt(duplicate, controlledContractRef(contract.getFileUrl()));
        }
    }

    @Override
    public RemoteCreditActionVo submitSupplement(RemoteInstallmentSupplementSubmitBo request) {
        validateSupplementRequest(request);
        CreditApply apply = requireApply(request.getMallOrderNo(), request.getCreditApplyNo(), request.getCustomerId());
        String contentJson = jsonMapper.writeValueAsString(request.getContent());
        String evidenceJson = jsonMapper.writeValueAsString(request.getEvidenceRefs());
        String requestHash = supplementRequestHash(request, contentJson, evidenceJson);
        SupplementStart start;
        try {
            start = transaction().execute(status -> createSupplement(request, apply, contentJson, evidenceJson, requestHash));
        } catch (DuplicateKeyException exception) {
            CreditInstallmentSupplement duplicate = supplementMapper.lambda()
                .eq(CreditInstallmentSupplement::getRequestId, request.getRequestId()).one();
            if (duplicate == null) {
                throw exception;
            }
            requireSameSupplement(duplicate, apply, requestHash);
            start = new SupplementStart(duplicate, false);
        }
        if (!start.created()) {
            return supplementReceipt(start.fact());
        }
        Long supplementId = start.fact().getSupplementId();
        RemoteRiskSupplementResultVo riskResult;
        try {
            riskResult = riskService.submitSupplement(riskSupplementRequest(request, apply, start.fact()));
        } catch (RuntimeException exception) {
            return supplementReceipt(markSupplementUnknown(supplementId, "风险补件响应未知,按原请求号查单"));
        }
        CreditInstallmentSupplement saved = transaction().execute(status ->
            applySupplementResult(supplementId, riskResult));
        return supplementReceipt(saved);
    }

    @Override
    public RemoteCreditActionVo getSupplement(String mallOrderNo, String creditApplyNo, Long customerId, String requestId) {
        CreditApply apply = requireApply(mallOrderNo, creditApplyNo, customerId);
        CreditInstallmentSupplement fact = supplementMapper.lambda()
            .eq(CreditInstallmentSupplement::getRequestId, requestId)
            .eq(CreditInstallmentSupplement::getApplyId, apply.getApplyId()).one();
        if (fact == null) {
            return null;
        }
        if ("SUCCESS".equals(fact.getStatus()) || "REJECTED".equals(fact.getStatus())) {
            return supplementReceipt(fact);
        }
        RemoteRiskSupplementResultVo result;
        try {
            result = riskService.getSupplement("CREDIT", fact.getRiskDecisionId(), customerId, requestId);
        } catch (RuntimeException exception) {
            return supplementReceipt(markSupplementUnknown(fact.getSupplementId(), "风险补件查单暂不可用"));
        }
        if (result == null) {
            return supplementReceipt(fact);
        }
        CreditInstallmentSupplement saved = transaction().execute(status -> applySupplementResult(fact.getSupplementId(), result));
        return supplementReceipt(saved);
    }

    private SupplementStart createSupplement(RemoteInstallmentSupplementSubmitBo request, CreditApply apply,
                                             String contentJson, String evidenceJson, String requestHash) {
        CreditInstallmentSupplement existing = supplementMapper.lambda()
            .eq(CreditInstallmentSupplement::getRequestId, request.getRequestId()).one();
        if (existing != null) {
            requireSameSupplement(existing, apply, requestHash);
            return new SupplementStart(existing, false);
        }
        RemoteInstallmentSupplementVo required = currentSupplements(apply).stream()
            .filter(item -> request.getItemCode().equals(item.getItemCode())).findFirst().orElse(null);
        if (required == null) {
            throw new ServiceException("补件项目不属于当前风险决策或已失效");
        }
        if (required.getDueTime() == null || !required.getDueTime().isAfter(LocalDateTime.now())) {
            throw new ServiceException("补件期限缺失或已过期");
        }
        CreditInstallmentSupplement sameItem = supplementMapper.lambda()
            .eq(CreditInstallmentSupplement::getRiskDecisionId, apply.getRiskDecisionId())
            .eq(CreditInstallmentSupplement::getItemCode, request.getItemCode()).one();
        if (sameItem != null) {
            throw new ServiceException("当前风险决策的补件项目已提交");
        }
        CreditInstallmentSupplement fact = new CreditInstallmentSupplement();
        fact.setSupplementId(IdWorker.getId());
        fact.setRequestId(request.getRequestId());
        fact.setApplyId(apply.getApplyId());
        fact.setMallOrderNo(apply.getMallOrderNo());
        fact.setCustomerId(apply.getCustomerId());
        fact.setRiskDecisionId(apply.getRiskDecisionId());
        fact.setItemCode(request.getItemCode());
        fact.setContentJson(contentJson);
        fact.setEvidenceRefsJson(evidenceJson);
        fact.setRequestHash(requestHash);
        fact.setReceiptNo("RS" + IdWorker.getId());
        fact.setStatus("PROCESSING");
        fact.setSubmittedTime(LocalDateTime.now());
        fact.setVersion(0);
        supplementMapper.insert(fact);
        return new SupplementStart(fact, true);
    }

    private RemoteRiskSupplementSubmitBo riskSupplementRequest(RemoteInstallmentSupplementSubmitBo request,
                                                               CreditApply apply, CreditInstallmentSupplement fact) {
        RemoteRiskSupplementSubmitBo riskRequest = new RemoteRiskSupplementSubmitBo();
        riskRequest.setRequestId(request.getRequestId());
        riskRequest.setDecisionId(fact.getRiskDecisionId());
        riskRequest.setCustomerId(apply.getCustomerId());
        riskRequest.setBizId(apply.getApplyId());
        riskRequest.setBizNo(apply.getApplyNo());
        riskRequest.setItemCodes(List.of(request.getItemCode()));
        riskRequest.setContent(request.getContent());
        List<RemoteRiskSupplementEvidence> evidences = request.getEvidenceRefs().stream().map(ref -> {
            RemoteRiskSupplementEvidence evidence = new RemoteRiskSupplementEvidence();
            evidence.setItemCode(request.getItemCode());
            evidence.setEvidenceResourceRef(ref.getEvidenceResourceRef());
            evidence.setEvidenceSha256(ref.getEvidenceSha256());
            return evidence;
        }).toList();
        riskRequest.setEvidences(evidences);
        return riskRequest;
    }

    /**
     * 按原补件请求号幂等回写异步重评事件结果。
     */
    public RemoteCreditActionVo applyReassessmentResult(String reassessmentRequestId, Long reassessmentDecisionId,
                                                       RiskResult result) {
        if (result == null || (StringUtils.isBlank(reassessmentRequestId) && reassessmentDecisionId == null)) {
            return null;
        }
        CreditInstallmentSupplement fact = StringUtils.isNotBlank(reassessmentRequestId)
            ? supplementMapper.lambda()
                .eq(CreditInstallmentSupplement::getReassessmentRequestId, reassessmentRequestId).one()
            : null;
        if (fact == null && reassessmentDecisionId != null) {
            fact = supplementMapper.lambda()
                .eq(CreditInstallmentSupplement::getReassessmentDecisionId, reassessmentDecisionId).one();
        }
        if (fact == null) {
            return null;
        }
        if ("SUCCESS".equals(fact.getStatus()) || "REJECTED".equals(fact.getStatus())) {
            return supplementReceipt(fact);
        }
        RemoteRiskSupplementResultVo mapped = new RemoteRiskSupplementResultVo();
        mapped.setRequestId(fact.getRequestId());
        mapped.setDecisionId(fact.getRiskDecisionId());
        mapped.setReassessmentDecisionId(result.getDecisionId() != null
            ? result.getDecisionId() : reassessmentDecisionId);
        mapped.setReassessmentRequestId(StringUtils.isNotBlank(result.getRequestId())
            ? result.getRequestId() : reassessmentRequestId);
        mapped.setProcessStatus(result.getProcessStatus());
        mapped.setRiskResult(result.getRiskResult());
        mapped.setFinalFlag(result.getFinalFlag());
        mapped.setReviewStatus(result.getReviewStatus());
        Long supplementId = fact.getSupplementId();
        CreditInstallmentSupplement saved = transaction().execute(status -> applySupplementResult(supplementId, mapped));
        return supplementReceipt(saved);
    }

    private CreditInstallmentSupplement applySupplementResult(Long supplementId, RemoteRiskSupplementResultVo result) {
        CreditInstallmentSupplement fact = supplementMapper.selectById(supplementId);
        if (fact == null) {
            throw new ServiceException("补件提交事实不存在");
        }
        if (result == null) {
            fact.setStatus("UNKNOWN");
            fact.setResultMessage("风险补件空响应,按原请求号查单");
            supplementMapper.updateById(fact);
            return fact;
        }
        if (!Objects.equals(fact.getRequestId(), result.getRequestId())
            || !Objects.equals(fact.getRiskDecisionId(), result.getDecisionId())) {
            fact.setStatus("UNKNOWN");
            fact.setResultMessage("风险补件回执归属冲突");
            supplementMapper.updateById(fact);
            return fact;
        }
        fact.setReassessmentDecisionId(result.getReassessmentDecisionId());
        fact.setReassessmentRequestId(result.getReassessmentRequestId());
        fact.setRiskResult(result.getRiskResult());
        fact.setReviewStatus(result.getReviewStatus());
        fact.setResultMessage(result.getReviewStatus());
        if ("PROCESSING".equals(result.getProcessStatus()) || "REASSESSING".equals(result.getReviewStatus())
            || "WAITING_SUPPLEMENT".equals(result.getReviewStatus())) {
            fact.setStatus("PROCESSING");
        } else if ("FAIL".equals(result.getProcessStatus())) {
            fact.setStatus("UNKNOWN");
            fact.setResultMessage("风险补件技术处理失败,按原请求号恢复");
        } else {
            fact.setStatus("SUCCESS");
        }
        supplementMapper.updateById(fact);
        return fact;
    }

    private CreditInstallmentSupplement markSupplementUnknown(Long supplementId, String message) {
        return transaction().execute(status -> {
            CreditInstallmentSupplement fact = supplementMapper.selectById(supplementId);
            if (fact == null) {
                throw new ServiceException("补件提交事实不存在");
            }
            if (!"SUCCESS".equals(fact.getStatus())) {
                fact.setStatus("UNKNOWN");
                fact.setResultMessage(message);
                supplementMapper.updateById(fact);
            }
            return fact;
        });
    }

    private RemoteCreditActionVo supplementReceipt(CreditInstallmentSupplement fact) {
        RemoteCreditActionVo receipt = new RemoteCreditActionVo();
        receipt.setActionRequestId(fact.getRequestId());
        receipt.setReceiptNo(fact.getReceiptNo());
        receipt.setActionType("SUPPLEMENT_SUBMIT");
        receipt.setStatus(fact.getStatus());
        receipt.setReason(fact.getResultMessage());
        receipt.setRequestHash(fact.getRequestHash());
        receipt.setFinishedTime(fact.getSubmittedTime());
        receipt.setRiskDecisionId(fact.getRiskDecisionId());
        receipt.setReassessmentDecisionId(fact.getReassessmentDecisionId());
        receipt.setReassessmentRequestId(fact.getReassessmentRequestId());
        receipt.setItemCode(fact.getItemCode());
        receipt.setRiskResult(fact.getRiskResult());
        receipt.setReviewStatus(fact.getReviewStatus());
        return receipt;
    }

    private void requireSameSupplement(CreditInstallmentSupplement fact, CreditApply apply, String requestHash) {
        if (!Objects.equals(fact.getApplyId(), apply.getApplyId()) || !Objects.equals(fact.getRequestHash(), requestHash)) {
            throw new ServiceException("相同补件请求号的归属或请求要素不一致");
        }
    }

    private String supplementRequestHash(RemoteInstallmentSupplementSubmitBo request, String contentJson,
                                         String evidenceJson) {
        return DigestUtil.sha256Hex(String.join("|", request.getRequestId(), request.getMallOrderNo(),
            request.getCreditApplyNo(), String.valueOf(request.getCustomerId()), request.getItemCode(),
            contentJson, evidenceJson));
    }

    private void validateSupplementRequest(RemoteInstallmentSupplementSubmitBo request) {
        if (request == null || StringUtils.isBlank(request.getRequestId()) || StringUtils.isBlank(request.getItemCode())
            || request.getContent() == null || request.getEvidenceRefs() == null
            || request.getContent().isEmpty() && request.getEvidenceRefs().isEmpty()) {
            throw new ServiceException("补件请求要素不完整");
        }
        for (RemoteSupplementEvidence ref : request.getEvidenceRefs()) {
            if (ref == null || ref.getEvidenceResourceRef() == null
                || !ref.getEvidenceResourceRef().matches("oss://credit/supplement/[A-Za-z0-9/_\\-.]+")
                || ref.getEvidenceResourceRef().contains("..") || ref.getEvidenceSha256() == null
                || !ref.getEvidenceSha256().matches("(?i)[0-9a-f]{64}")) {
                throw new ServiceException("补件证据必须为受控引用及SHA-256");
            }
        }
    }

    @Override
    public RemoteCreditActionVo revokeConsent(RemoteInstallmentConsentRevokeBo request) {
        if (request == null || StringUtils.isBlank(request.getRequestId()) || StringUtils.isBlank(request.getConsentType())) {
            throw new ServiceException("授权撤回请求要素不完整");
        }
        CreditApply apply = requireApply(request.getMallOrderNo(), request.getCreditApplyNo(), request.getCustomerId());
        String hash = DigestUtil.sha256Hex(String.join("|", request.getRequestId(), request.getMallOrderNo(),
            request.getCreditApplyNo(), String.valueOf(request.getCustomerId()), request.getConsentType()));
        return transaction().execute(status -> {
            CreditInstallmentCommand duplicate = commandMapper.lambda()
                .eq(CreditInstallmentCommand::getRequestId, request.getRequestId()).one();
            if (duplicate != null) {
                requireSameHash(duplicate, hash);
                return receipt(duplicate);
            }
            CreditCustomerConsent latest = consentMapper.lambda().eq(CreditCustomerConsent::getApplyId, apply.getApplyId())
                .eq(CreditCustomerConsent::getConsentType, request.getConsentType())
                .orderByDesc(CreditCustomerConsent::getId).list().stream().findFirst().orElse(null);
            if (latest != null && latest.getRevokedTime() == null) {
                consentService.revokeConsent(latest.getId());
            }
            CreditInstallmentCommand command = newCommand("CONSENT_REVOKE", request.getRequestId(), apply, hash);
            command.setConsentType(request.getConsentType());
            commandMapper.insert(command);
            return receipt(command);
        });
    }

    @Override
    public RemoteRepayPlanVo getRepaymentPlan(String mallOrderNo, Long customerId) {
        RemoteRepayPlanVo result = new RemoteRepayPlanVo();
        result.setLoanStatus("NOT_DISBURSED");
        Long resolvedCustomerId = applyMapper.resolveCustomerIdByMallOrder(mallOrderNo, customerId);
        LoanApply loanApply = loanApplyMapper.lambda().eq(LoanApply::getPartnerReqNo, mallOrderNo)
            .eq(LoanApply::getCustomerId, resolvedCustomerId).one();
        if (loanApply == null) {
            return result;
        }
        result.setCurrency(loanApply.getCurrency());
        result.setLoanStatus(loanApply.getProcessStatus());
        LoanContract loan = loanContractMapper.lambda().eq(LoanContract::getLoanApplyId, loanApply.getLoanApplyId()).one();
        if (loan == null || loan.getBillNo() == null || "DISBURSING".equals(loanApply.getProcessStatus())) {
            if ("DISBURSING".equals(loanApply.getProcessStatus())) {
                result.setLoanStatus("NOT_DISBURSED");
            }
            return result;
        }
        result.setBillNo(loan.getBillNo());
        result.setCurrency(loan.getCurrency());
        result.setLoanStatus(loan.getBizStatus());
        result.setPrincipal(loan.getPrincipal());
        result.setLoanTerm(loan.getLoanTerm());
        result.setInterestRate(loan.getInterestRate());
        result.setCatRate(loan.getCatRate());
        result.setRepayMethod(loan.getRepayMethod());
        result.setDisburseTime(loan.getDisburseTime());
        result.setTotalInterest(loan.getTotalInterest());
        result.setTotalTax(loan.getTotalTax());
        result.setTotalAmount(loan.getTotalAmount());
        result.getSchedules().addAll(repayScheduleMapper.lambda()
            .eq(RepaySchedule::getLoanContractId, loan.getLoanContractId())
            .orderByAsc(RepaySchedule::getPeriod).list().stream().map(this::scheduleVo).toList());
        return result;
    }

    @Override
    public RemoteContractContentVo getContractContent(String mallOrderNo, Long customerId, Long contractId,
                                                      Integer contractVersion, boolean temporaryUrlRequired) {
        CreditApply apply = applyMapper.lambda().eq(CreditApply::getMallOrderNo, mallOrderNo)
            .eq(CreditApply::getMallUserId, customerId).one();
        if (apply == null) {
            apply = applyMapper.lambda().eq(CreditApply::getMallOrderNo, mallOrderNo)
                .eq(CreditApply::getCustomerId, customerId).one();
        }
        CreditContract contract = contractId == null ? null : contractMapper.selectById(contractId);
        if (apply == null || contract == null || !Objects.equals(contract.getApplyId(), apply.getApplyId())
            || contractVersion == null || contractVersion <= 0) {
            return null;
        }
        if (!Objects.equals(apply.getCustomerId(), customerId) && !Objects.equals(apply.getMallUserId(), customerId)) {
            return null;
        }
        RemoteContractContentVo result = new RemoteContractContentVo();
        result.setContractId(contractId);
        result.setContractVersion(contractVersion);
        String ref = controlledContractRef(contract.getFileUrl());
        if (ref == null && creditApprovedOfferMapper != null) {
            CreditApprovedOffer offer = creditApprovedOfferMapper.lambda()
                .eq(CreditApprovedOffer::getApplyId, apply.getApplyId())
                .eq(CreditApprovedOffer::getContractId, contractId)
                .eq(CreditApprovedOffer::getContractVersion, contractVersion)
                .in(CreditApprovedOffer::getStatus, "CONFIRMED", "SIGNED")
                .orderByDesc(CreditApprovedOffer::getOfferVersion, CreditApprovedOffer::getOfferId)
                .last("limit 1").one();
            if (offer == null) {
                return null;
            }
            CreditCustomer customer = creditCustomerMapper == null ? null
                : creditCustomerMapper.selectById(apply.getCustomerId());
            MexicanInstallmentContractRenderer.ContractDocument document = contractRenderer.render(
                apply, offer, contract, customer, contractVersion, jsonMapper);
            result.setHtmlContent(document.htmlContent());
            result.setContentSha256(document.contentSha256());
            return result;
        }
        CreditInstallmentCommand latestSign = latest(commandMapper.lambda()
            .eq(CreditInstallmentCommand::getApplyId, apply.getApplyId())
            .eq(CreditInstallmentCommand::getCommandType, "CONTRACT_SIGN")
            .orderByDesc(CreditInstallmentCommand::getCommandId).list(), "CONTRACT_SIGN");
        if ((latestSign == null && contractVersion != 1)
            || (latestSign != null && !Objects.equals(latestSign.getContractVersion(), contractVersion))) {
            return null;
        }
        if (ref == null) {
            return null;
        }
        if (temporaryUrlRequired) {
            Duration ttl = identityProperties.getEvidenceUrlTtl();
            result.setDownloadUrl(evidenceStorage.createTemporaryUrl(ref, ttl));
            result.setExpireTime(LocalDateTime.now().plus(ttl));
        } else {
            result.setContentResourceRef(ref);
        }
        return result;
    }

    private List<RemoteInstallmentSupplementVo> currentSupplements(CreditApply apply) {
        if (apply.getRiskDecisionId() == null || !"SUPPLEMENT".equals(apply.getRiskResult())
            || "Y".equals(apply.getRiskFinalFlag())) {
            return List.of();
        }
        String requestId = effectiveRiskRequestId(apply);
        RiskResult decision = riskService.getDecision("CREDIT", requestId);
        if (decision == null || !Objects.equals(apply.getRiskDecisionId(), decision.getDecisionId())
            || StringUtils.isNotBlank(decision.getRequestId()) && !requestId.equals(decision.getRequestId())
            || !"SUPPLEMENT".equals(decision.getRiskResult()) || Boolean.TRUE.equals(decision.getFinalFlag())
            || "FAIL".equals(decision.getProcessStatus()) || decision.getSupplementItems() == null) {
            return List.of();
        }
        LocalDateTime dueTime = decision.getDueTime() != null ? decision.getDueTime() : decision.getSupplementDeadline();
        String status = StringUtils.blankToDefault(decision.getReviewStatus(), "WAITING_SUPPLEMENT");
        return decision.getSupplementItems().stream().filter(StringUtils::isNotBlank).distinct().map(itemCode -> {
            RemoteInstallmentSupplementVo supplement = new RemoteInstallmentSupplementVo();
            supplement.setItemCode(itemCode);
            supplement.setDueTime(dueTime);
            supplement.setStatus(status);
            return supplement;
        }).toList();
    }

    private String effectiveRiskRequestId(CreditApply apply) {
        if (creditApplyVersionMapper != null) {
            try {
                CreditApplyVersion version = creditApplyVersionMapper.selectLatestByApplyId(apply.getApplyId());
                if (version != null && StringUtils.isNotBlank(version.getRiskRequestId())) {
                    return version.getRiskRequestId();
                }
            } catch (RuntimeException exception) {
                org.slf4j.LoggerFactory.getLogger(getClass()).debug("解析版本化授信请求号失败,applyId={}",
                    apply.getApplyId(), exception);
            }
        }
        return apply.getApplyNo();
    }

    private RemoteInstallmentPlanVo buildOfferedPlan(CreditApply apply, CreditInstallmentCommand selected) {
        CreditProduct product = productMapper.selectById(apply.getProductId());
        BigDecimal amount = apply.getApproveAmount() != null ? apply.getApproveAmount()
            : apply.getRiskSuggestAmount() != null ? apply.getRiskSuggestAmount() : apply.getApplyAmount();
        Integer term = apply.getApproveTerm() != null ? apply.getApproveTerm()
            : apply.getRiskSuggestTerm() != null ? apply.getRiskSuggestTerm() : apply.getApplyTerm();
        BigDecimal rate = apply.getApproveRate() != null ? apply.getApproveRate()
            : apply.getRiskSuggestRate() != null ? apply.getRiskSuggestRate()
            : product != null ? product.getInterestRate() : null;
        if (product == null || amount == null || term == null || term <= 0 || rate == null
            || product.getRepayMethod() == null) {
            return null;
        }
        RemoteInstallmentPlanVo plan = new RemoteInstallmentPlanVo();
        plan.setPlanId("PLAN-" + apply.getApplyNo());
        plan.setPlanVersion(1);
        plan.setAmount(amount);
        plan.setTerm(term);
        plan.setInterestRate(rate);
        plan.setCurrency(apply.getCurrency() != null ? apply.getCurrency() : product.getCurrency());
        plan.setExpireTime(product.getExpireDate());
        plan.setStatus(product.getExpireDate() != null && !product.getExpireDate().isAfter(LocalDateTime.now())
            ? "EXPIRED" : selected != null && plan.getPlanId().equals(selected.getPlanId())
            && plan.getPlanVersion().equals(selected.getPlanVersion()) ? "CONFIRMED" : "AVAILABLE");
        LoanContract preview = new LoanContract();
        preview.setPrincipal(amount);
        preview.setLoanTerm(term);
        preview.setInterestRate(rate);
        preview.setRepayMethod(product.getRepayMethod());
        preview.setDisburseTime(apply.getApproveTime());
        RepayPlanResult calculated = repayPlanEngine.generate(preview, product.getTaxRate(), product.getFeeRate());
        plan.setFeeAmount(calculated.getTotalFee());
        plan.setTaxAmount(calculated.getTotalTax());
        plan.setTotalAmount(calculated.getTotalAmount());
        plan.getRepaymentPreview().addAll(calculated.getSchedules().stream().map(this::scheduleVo).toList());
        return plan;
    }

    private RemoteRepayScheduleVo scheduleVo(RepaySchedule schedule) {
        RemoteRepayScheduleVo vo = new RemoteRepayScheduleVo();
        vo.setPeriod(schedule.getPeriod());
        vo.setDueDate(schedule.getDueDate());
        vo.setPrincipal(schedule.getPrincipal());
        vo.setInterest(schedule.getInterest());
        vo.setFee(schedule.getFee());
        vo.setTax(schedule.getTax());
        vo.setOverdueFee(schedule.getOverdueFee());
        vo.setPaidPrincipal(schedule.getPaidPrincipal());
        vo.setPaidInterest(schedule.getPaidInterest());
        vo.setPaidFee(schedule.getPaidFee());
        vo.setPaidTax(schedule.getPaidTax());
        vo.setRemainAmount(schedule.getRemainAmount());
        vo.setBizStatus(schedule.getBizStatus());
        vo.setSettleDate(schedule.getSettleDate());
        return vo;
    }

    private String controlledContractRef(String value) {
        if (value == null || !value.matches("oss://credit/contract/[A-Za-z0-9/_\\-.]+") || value.contains("..")) {
            return null;
        }
        return value;
    }

    private CreditInstallmentCommand newCommand(String type, String requestId, CreditApply apply, String requestHash) {
        CreditInstallmentCommand command = new CreditInstallmentCommand();
        command.setCommandId(IdWorker.getId());
        command.setRequestId(requestId);
        command.setCommandType(type);
        command.setApplyId(apply.getApplyId());
        command.setMallOrderNo(apply.getMallOrderNo());
        command.setCustomerId(apply.getCustomerId());
        command.setRequestHash(requestHash);
        command.setReceiptNo("RC" + IdWorker.getId());
        command.setStatus("SUCCESS");
        command.setVersion(0);
        return command;
    }

    private RemoteCreditActionVo receipt(CreditInstallmentCommand command) {
        RemoteCreditActionVo receipt = new RemoteCreditActionVo();
        receipt.setActionRequestId(command.getRequestId());
        receipt.setReceiptNo(command.getReceiptNo());
        receipt.setStatus("SUCCESS");
        receipt.setActionType(command.getCommandType());
        receipt.setRequestHash(command.getRequestHash());
        receipt.setFinishedTime(command.getCreateTime() != null ? command.getCreateTime() : LocalDateTime.now());
        return receipt;
    }

    private RemoteCreditActionVo revisionReceipt(CreditInstallmentCommand command, String contentRef) {
        RemoteCreditActionVo receipt = receipt(command);
        receipt.setStatus("REVISION_PENDING");
        receipt.setContractId(command.getContractId());
        receipt.setPreviousContractVersion(command.getPreviousContractVersion());
        receipt.setContractVersion(command.getContractVersion());
        receipt.setContentResourceRef(contentRef);
        receipt.setReason(command.getRevisionReason());
        return receipt;
    }

    private void fillStepAndActions(RemoteCreditJourneyVo journey, CreditApply apply, String kycStatus,
                                    CreditInstallmentCommand plan, CreditInstallmentCommand sign) {
        if (!"PASS".equals(kycStatus)) {
            journey.setCurrentStep("IDENTITY");
            journey.getAllowedActions().add("START_IDENTITY");
        } else if (!"Y".equals(apply.getRiskFinalFlag())) {
            journey.setCurrentStep("RISK");
        } else if ("REJECT".equals(apply.getRiskResult())) {
            journey.setCurrentStep("REJECTED");
        } else if (plan == null) {
            journey.setCurrentStep("PLAN");
            journey.getAllowedActions().add("CONFIRM_PLAN");
        } else if (sign == null) {
            journey.setCurrentStep("CONTRACT");
            journey.getAllowedActions().add("SIGN_CONTRACT");
        } else {
            journey.setCurrentStep("COMPLETED");
        }
    }

    private CreditInstallmentCommand latest(List<CreditInstallmentCommand> commands, String type) {
        return commands.stream().filter(item -> type.equals(item.getCommandType())).findFirst().orElse(null);
    }

    private CreditInstallmentCommand latestAfter(List<CreditInstallmentCommand> commands, String type, long minimumId) {
        return commands.stream().filter(item -> type.equals(item.getCommandType()) && item.getCommandId() > minimumId)
            .findFirst().orElse(null);
    }

    private CreditApply requireApply(String mallOrderNo, String applyNo, Long customerId) {
        CreditApply apply = applyMapper.lambda().eq(CreditApply::getApplyNo, applyNo)
            .eq(CreditApply::getMallOrderNo, mallOrderNo).eq(CreditApply::getCustomerId, customerId).one();
        if (apply == null) {
            throw new ServiceException("授信申请或客户归属不匹配");
        }
        return apply;
    }

    private void requireLegacyJourney(Long applyId) {
        if (creditApplyVersionMapper != null && creditApplyVersionMapper.selectCount(
            com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.folypay.credit.domain.CreditApplyVersion>lambdaQuery()
                .eq(com.folypay.credit.domain.CreditApplyVersion::getApplyId, applyId)) > 0) {
            throw new ServiceException("版本化授信必须使用新版方案确认或合同签署入口");
        }
    }

    private void requireOwnedCommand(CreditInstallmentCommand command, CreditApply apply) {
        if (!Objects.equals(command.getApplyId(), apply.getApplyId())) {
            throw new ServiceException("签署命令或客户归属不匹配");
        }
    }

    private void requireSameHash(CreditInstallmentCommand command, String requestHash) {
        if (!Objects.equals(command.getRequestHash(), requestHash)) {
            throw new ServiceException("相同请求号的命令要素不一致");
        }
    }

    private void validatePlan(RemoteInstallmentPlanConfirmBo request) {
        if (request == null || StringUtils.isBlank(request.getConfirmationRequestId())
            || StringUtils.isBlank(request.getPlanId()) || request.getPlanVersion() == null
            || request.getPlanVersion() <= 0) {
            throw new ServiceException("方案确认请求要素不完整");
        }
    }

    private void validateSign(RemoteInstallmentContractSignBo request) {
        if (request == null || StringUtils.isBlank(request.getSignRequestId()) || request.getContractId() == null
            || request.getContractVersion() == null || request.getContractVersion() <= 0
            || request.getEvidenceSha256() == null || !request.getEvidenceSha256().matches("(?i)[0-9a-f]{64}")
            || request.getEvidenceResourceRef() == null
            || !request.getEvidenceResourceRef().matches("oss://credit/contract/[A-Za-z0-9/_\\-.]+")
            || request.getEvidenceResourceRef().contains("..")) {
            throw new ServiceException("合同签署请求要素或受控凭证不合法");
        }
    }

    private void validateRevision(RemoteInstallmentContractRevisionBo request) {
        if (request == null || StringUtils.isBlank(request.getRevisionRequestId())
            || request.getContractId() == null || request.getContractVersion() == null
            || request.getContractVersion() <= 0 || StringUtils.isBlank(request.getReason())) {
            throw new ServiceException("合同修订请求要素不完整");
        }
        boolean hasRef = StringUtils.isNotBlank(request.getEvidenceResourceRef());
        boolean hasHash = StringUtils.isNotBlank(request.getEvidenceSha256());
        if (hasRef != hasHash || (hasRef && (!request.getEvidenceResourceRef()
            .matches("oss://credit/contract/[A-Za-z0-9/_\\-.]+") || request.getEvidenceResourceRef().contains("..")
            || !request.getEvidenceSha256().matches("(?i)[0-9a-f]{64}")))) {
            throw new ServiceException("合同修订证据引用和SHA-256必须成对且受控");
        }
    }

    private TransactionTemplate transaction() {
        return new TransactionTemplate(transactionManager);
    }

    private record SupplementStart(CreditInstallmentSupplement fact, boolean created) {
    }

}
