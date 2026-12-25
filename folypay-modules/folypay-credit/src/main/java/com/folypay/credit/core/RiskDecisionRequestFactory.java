package com.folypay.credit.core;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 风险决策请求工厂。完整快照在决策发起前一次性构造，重试直接复用 Outbox 报文。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Component
@RequiredArgsConstructor
public class RiskDecisionRequestFactory {

    public static final String CREDIT_CONTEXT_VERSION = "credit-intake-v1";
    public static final String LOAN_CONTEXT_VERSION = "loan-approval-v1";
    public static final String OFFLINE_DATA_VERSION = "local-baseline-v1";

    private final CreditContractMapper contractMapper;
    private final CreditLineMapper lineMapper;
    private final CreditProductMapper productMapper;
    private final CreditApplyMapper applyMapper;

    /**
     * 构造完整授信进件快照，包含本次原始申请、客户、授权、设备及财务资料。
     */
    public RemoteRiskDecisionBo creditSnapshot(CreditApply apply, RemoteApplyMessage message) {
        CreditProduct product = productMapper.selectById(apply.getProductId());
        if (product == null) {
            throw new ServiceException("授信风险上下文不完整,必须存在信贷产品");
        }
        RemoteRiskDecisionBo request = creditRequest(apply);
        Map<String, Object> snapshot = request.getContextSnapshot();
        snapshot.put("baseRate", product.getInterestRate());
        snapshot.put("riskPremium", BigDecimal.ZERO);
        snapshot.put("riskAmountLimit", apply.getApplyAmount());
        snapshot.put("intake", message);
        request.getExtensions().put("contextVersion", CREDIT_CONTEXT_VERSION);
        return request;
    }

    /**
     * 构造用信时点快照，固定授信合同、额度、产品和最新风险信号。
     */
    public RemoteRiskDecisionBo loanSnapshot(LoanApply apply) {
        CreditContract contract = contractMapper.selectById(apply.getCreditContractId());
        CreditLine line = lineMapper.selectById(apply.getLineId());
        CreditProduct product = productMapper.selectById(apply.getProductId());
        if (contract == null || line == null || product == null) {
            throw new ServiceException("用信风险上下文不完整,必须存在授信合同、额度和产品");
        }
        CreditApply sourceApply = applyMapper.selectById(contract.getApplyId());
        if (sourceApply == null || sourceApply.getBuroScore() == null && sourceApply.getRiskScore() == null) {
            throw new ServiceException("用信风险上下文不完整,缺少原授信征信或风险评分");
        }
        RemoteRiskDecisionBo request = loanRequest(apply);
        Map<String, Object> snapshot = request.getContextSnapshot();
        snapshot.put("baseScore", sourceApply.getBuroScore() != null
            ? sourceApply.getBuroScore() : sourceApply.getRiskScore());
        snapshot.put("buroScore", sourceApply.getBuroScore());
        snapshot.put("creditRiskScore", sourceApply.getRiskScore());
        snapshot.put("baseRate", apply.getInterestRate() != null ? apply.getInterestRate() : product.getInterestRate());
        snapshot.put("riskPremium", BigDecimal.ZERO);
        snapshot.put("riskAmountLimit", line.getAvailableAmount());
        snapshot.put("creditContract", contractSnapshot(contract));
        snapshot.put("creditLine", lineSnapshot(line));
        snapshot.put("product", productSnapshot(product));
        Map<String, Object> latestSignals = new LinkedHashMap<>();
        latestSignals.put("deviceId", apply.getDeviceId());
        latestSignals.put("lineStatus", line.getBizStatus());
        latestSignals.put("availableAmount", line.getAvailableAmount());
        latestSignals.put("contractStatus", contract.getBizStatus());
        snapshot.put("latestRiskSignals", latestSignals);
        request.getExtensions().put("contextVersion", LOAN_CONTEXT_VERSION);
        return request;
    }

    /** 保留5.1/5.2节点所需的基础授信请求构造。 */
    public static RemoteRiskDecisionBo creditRequest(CreditApply apply) {
        RemoteRiskDecisionBo request = baseRequest("CREDIT", apply.getApplyId(), apply.getApplyNo(),
            apply.getCustomerId(), apply.getProductId(), apply.getApplyChannel(), apply.getPartnerReqNo(),
            apply.getCreateTime());
        Map<String, Object> snapshot = request.getContextSnapshot();
        snapshot.put("applyAmount", apply.getApplyAmount());
        snapshot.put("currency", apply.getCurrency());
        snapshot.put("applyTerm", apply.getApplyTerm());
        snapshot.put("purpose", apply.getPurpose());
        snapshot.put("applyIp", apply.getApplyIp());
        snapshot.put("deviceId", apply.getDeviceId());
        snapshot.put("buroScore", apply.getBuroScore());
        if (apply.getBuroScore() != null) {
            snapshot.put("baseScore", apply.getBuroScore());
        }
        snapshot.put("offlineDataVersion", OFFLINE_DATA_VERSION);
        request.getExtensions().put("contextVersion", CREDIT_CONTEXT_VERSION);
        return request;
    }

    /** 保留5.1/5.2节点所需的基础用信请求构造。 */
    public static RemoteRiskDecisionBo loanRequest(LoanApply apply) {
        RemoteRiskDecisionBo request = baseRequest("LOAN", apply.getLoanApplyId(), apply.getApplyNo(),
            apply.getCustomerId(), apply.getProductId(), apply.getApplyChannel(), apply.getPartnerReqNo(),
            apply.getCreateTime());
        Map<String, Object> snapshot = request.getContextSnapshot();
        snapshot.put("creditContractId", apply.getCreditContractId());
        snapshot.put("lineId", apply.getLineId());
        snapshot.put("loanAmount", apply.getLoanAmount());
        snapshot.put("currency", apply.getCurrency());
        snapshot.put("loanTerm", apply.getLoanTerm());
        snapshot.put("repayMethod", apply.getRepayMethod());
        snapshot.put("interestRate", apply.getInterestRate());
        snapshot.put("purpose", apply.getPurpose());
        snapshot.put("deviceId", apply.getDeviceId());
        snapshot.put("offlineDataVersion", OFFLINE_DATA_VERSION);
        request.getExtensions().put("contextVersion", LOAN_CONTEXT_VERSION);
        return request;
    }

    private static RemoteRiskDecisionBo baseRequest(String sceneCode, Long bizId, String bizNo, Long customerId,
                                                    Long productId, String channelCode, String partnerReqNo,
                                                    LocalDateTime occurredAt) {
        RemoteRiskDecisionBo request = new RemoteRiskDecisionBo();
        request.setRequestId(bizNo);
        request.setSceneCode(sceneCode);
        request.setBizType(sceneCode);
        request.setBizId(bizId);
        request.setBizNo(bizNo);
        request.setChannelCode(channelCode);
        request.setCustomerId(customerId);
        request.setProductId(productId);
        request.setOccurredAt(occurredAt != null ? occurredAt : LocalDateTime.now());
        request.setContextSnapshot(new LinkedHashMap<>());
        request.getExtensions().put("partnerReqNo", partnerReqNo);
        return request;
    }

    private Map<String, Object> contractSnapshot(CreditContract contract) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("contractId", contract.getContractId());
        value.put("contractNo", contract.getContractNo());
        value.put("customerId", contract.getCustomerId());
        value.put("productId", contract.getProductId());
        value.put("contractAmount", contract.getContractAmount());
        value.put("currency", contract.getCurrency());
        value.put("interestRate", contract.getInterestRate());
        value.put("effectiveDate", contract.getEffectiveDate());
        value.put("expireDate", contract.getExpireDate());
        value.put("bizStatus", contract.getBizStatus());
        return value;
    }

    private Map<String, Object> lineSnapshot(CreditLine line) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("lineId", line.getLineId());
        value.put("creditContractId", line.getCreditContractId());
        value.put("customerId", line.getCustomerId());
        value.put("productId", line.getProductId());
        value.put("totalAmount", line.getTotalAmount());
        value.put("usedAmount", line.getUsedAmount());
        value.put("availableAmount", line.getAvailableAmount());
        value.put("frozenAmount", line.getFrozenAmount());
        value.put("currency", line.getCurrency());
        value.put("effectiveDate", line.getEffectiveDate());
        value.put("expireDate", line.getExpireDate());
        value.put("version", line.getVersion());
        value.put("bizStatus", line.getBizStatus());
        return value;
    }

    private Map<String, Object> productSnapshot(CreditProduct product) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("productId", product.getProductId());
        value.put("productCode", product.getProductCode());
        value.put("currency", product.getCurrency());
        value.put("minAmount", product.getMinAmount());
        value.put("maxAmount", product.getMaxAmount());
        value.put("minTerm", product.getMinTerm());
        value.put("maxTerm", product.getMaxTerm());
        value.put("interestRate", product.getInterestRate());
        value.put("effectiveDate", product.getEffectiveDate());
        value.put("expireDate", product.getExpireDate());
        value.put("bizStatus", product.getBizStatus());
        return value;
    }
}
