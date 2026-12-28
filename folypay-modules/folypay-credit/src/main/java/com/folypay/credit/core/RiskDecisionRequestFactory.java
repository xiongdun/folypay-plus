package com.folypay.credit.core;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyPayload;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditCustomerContact;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.domain.CreditLoanOverdueStats;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyPayloadMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditCustomerContactMapper;
import com.folypay.credit.mapper.CreditCustomerDeviceMapper;
import com.folypay.credit.mapper.CreditCustomerFinanceMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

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
    public static final String LIMIT_ADJUST_CONTEXT_VERSION = "limit-adjust-v1";

    private final CreditContractMapper contractMapper;
    private final CreditLineMapper lineMapper;
    private final CreditProductMapper productMapper;
    private final CreditApplyMapper applyMapper;

    @Autowired(required = false)
    CreditCustomerMapper customerMapper;
    @Autowired(required = false)
    CreditCustomerFinanceMapper financeMapper;
    @Autowired(required = false)
    LoanContractMapper loanContractMapper;
    @Autowired(required = false)
    RepayScheduleMapper repayScheduleMapper;
    @Autowired(required = false)
    CreditCustomerDeviceMapper deviceMapper;
    @Autowired(required = false)
    CreditCustomerContactMapper contactMapper;
    @Autowired(required = false)
    CreditApplyPayloadMapper payloadMapper;
    @Lazy
    @Autowired(required = false)
    com.folypay.credit.service.IIdentityVerificationService identityVerificationService;
    @Autowired(required = false)
    FraudSignalAssembler fraudSignalAssembler;
    JsonMapper snapshotJsonMapper = JsonMapper.builder().build();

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
        snapshot.put("productType", product.getProductType());
        if (apply.getBuroScore() != null) {
            snapshot.put("bureau_score", apply.getBuroScore());
        }
        populateCreditIncomeAndDebt(snapshot, apply);
        snapshot.put("intake", message);
        snapshot.put("storeContext", creditStoreContext(apply, message));
        if (message.getDevice() != null) {
            Map<String, Object> deviceSignals = new LinkedHashMap<>();
            deviceSignals.put("rooted", message.getDevice().getRooted());
            deviceSignals.put("emulator", message.getDevice().getEmulator());
            deviceSignals.put("tampered", message.getDevice().getTampered());
            deviceSignals.put("hook", message.getDevice().getHook());
            deviceSignals.put("proxy", message.getDevice().getProxy());
            deviceSignals.put("sensorConsistent", message.getDevice().getSensorConsistent());
            deviceSignals.put("captureVersion", message.getDevice().getCaptureVersion());
            deviceSignals.put("captureSource", message.getDevice().getCaptureSource());
            snapshot.put("deviceSignals", deviceSignals);
        }
        if (fraudSignalAssembler != null) {
            snapshot.putAll(fraudSignalAssembler.assemble(apply, message, product));
        }
        request.getExtensions().put("contextVersion", CREDIT_CONTEXT_VERSION);
        return request;
    }

    private void populateCreditIncomeAndDebt(Map<String, Object> snapshot, CreditApply apply) {
        Long applyId = apply.getApplyId();
        Long customerId = apply.getCustomerId();
        BigDecimal monthlyIncome = applyId == null || financeMapper == null ? null
            : financeMapper.sumMonthlyIncome(applyId);
        if (monthlyIncome == null && customerMapper != null && customerId != null) {
            CreditCustomer customer = customerMapper.selectLatestByCustomerId(customerId);
            monthlyIncome = customer == null ? null : customer.getMonthlyIncome();
        }
        if (monthlyIncome != null) {
            snapshot.put("monthlyIncome", monthlyIncome);
        }
        BigDecimal monthlyDebt = applyId == null || financeMapper == null ? null
            : financeMapper.sumMonthlyObligation(applyId);
        if (monthlyDebt != null) {
            snapshot.put("monthlyDebt", monthlyDebt);
        }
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
        snapshot.put("customerProfile", customerProfile(apply.getCustomerId(), sourceApply));
        snapshot.put("incomeAndDebt", incomeAndDebt(apply.getCustomerId(), sourceApply));
        snapshot.put("activeLoans", activeLoans(apply.getCustomerId()));
        snapshot.put("repaymentHistory", repaymentHistory(apply.getCustomerId()));
        snapshot.put("lineUsage", lineUsage(line));
        snapshot.put("kycContext", kycContext(apply.getCustomerId(), sourceApply));
        snapshot.put("deviceContext", deviceContext(apply, sourceApply));
        snapshot.put("storeContext", storeContext(apply, sourceApply));
        snapshot.put("contactSummary", contactSummary(sourceApply));
        snapshot.put("loanApplication", loanApplication(apply));
        request.getExtensions().put("contextVersion", LOAN_CONTEXT_VERSION);
        request.getExtensions().put("snapshotSchemaVersion", "loan-snapshot-v2");
        return request;
    }

    private Map<String, Object> customerProfile(Long customerId, CreditApply sourceApply) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("customerId", customerId);
        CreditCustomer customer = customerId == null || customerMapper == null ? null
            : customerMapper.selectLatestByCustomerId(customerId);
        if (customer != null) {
            value.put("customerNo", customer.getCustomerNo());
            value.put("kycLevel", customer.getKycLevel());
            value.put("kycCompletedTime", customer.getKycCompletedTime());
            value.put("processStatus", customer.getProcessStatus());
            value.put("bizStatus", customer.getBizStatus());
            value.put("occupation", customer.getOccupation());
            value.put("state", customer.getState());
            value.put("municipality", customer.getMunicipality());
            value.put("monthlyIncome", customer.getMonthlyIncome());
            value.put("buroScore", customer.getBuroScore());
            value.put("registerChannel", customer.getRegisterChannel());
            value.put("lang", customer.getLang());
        }
        if (sourceApply != null) {
            value.put("applyChannel", sourceApply.getApplyChannel());
            if (sourceApply.getBuroScore() != null) {
                value.put("buroScore", sourceApply.getBuroScore());
            }
            value.put("riskScore", sourceApply.getRiskScore());
            value.put("purpose", sourceApply.getPurpose());
        }
        return value;
    }

    private Map<String, Object> incomeAndDebt(Long customerId, CreditApply sourceApply) {
        Map<String, Object> value = new LinkedHashMap<>();
        Long applyId = sourceApply == null ? null : sourceApply.getApplyId();
        value.put("applyId", applyId);
        BigDecimal monthlyIncome = applyId == null || financeMapper == null ? null
            : financeMapper.sumMonthlyIncome(applyId);
        if (monthlyIncome == null) {
            CreditCustomer customer = customerId == null || customerMapper == null ? null
                : customerMapper.selectLatestByCustomerId(customerId);
            monthlyIncome = customer == null ? null : customer.getMonthlyIncome();
        }
        BigDecimal monthlyObligation = applyId == null || financeMapper == null ? null
            : financeMapper.sumMonthlyObligation(applyId);
        BigDecimal obligationBalance = applyId == null || financeMapper == null ? null
            : financeMapper.sumObligationBalance(applyId);
        BigDecimal activeOutstanding = customerId == null || repayScheduleMapper == null ? null
            : repayScheduleMapper.selectOutstandingByCustomerId(customerId);
        value.put("monthlyIncome", monthlyIncome);
        value.put("declaredMonthlyObligation", zeroIfNull(monthlyObligation));
        value.put("declaredObligationBalance", zeroIfNull(obligationBalance));
        value.put("activeLoanOutstanding", zeroIfNull(activeOutstanding));
        if (monthlyIncome != null && monthlyIncome.compareTo(BigDecimal.ZERO) > 0 && monthlyObligation != null) {
            value.put("declaredDebtIncomeRate", monthlyObligation.divide(monthlyIncome, 4, RoundingMode.HALF_UP));
        }
        return value;
    }

    private List<Map<String, Object>> activeLoans(Long customerId) {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (customerId == null || loanContractMapper == null) {
            return rows;
        }
        List<LoanContract> contracts = loanContractMapper.selectActiveByCustomerId(customerId);
        if (contracts == null) {
            return rows;
        }
        for (LoanContract loan : contracts) {
            if (loan == null) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("loanContractId", loan.getLoanContractId());
            row.put("billNo", loan.getBillNo());
            row.put("principal", loan.getPrincipal());
            row.put("currency", loan.getCurrency());
            row.put("interestRate", loan.getInterestRate());
            row.put("loanTerm", loan.getLoanTerm());
            row.put("repayMethod", loan.getRepayMethod());
            row.put("disburseTime", loan.getDisburseTime());
            row.put("bizStatus", loan.getBizStatus());
            rows.add(row);
        }
        return rows;
    }

    private Map<String, Object> repaymentHistory(Long customerId) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("overdueScheduleCount", 0L);
        value.put("overdueAmount", BigDecimal.ZERO);
        value.put("overdueLoanCount", 0L);
        value.put("maxOverdueDays", 0L);
        value.put("overdueFlag", false);
        if (customerId == null || repayScheduleMapper == null) {
            return value;
        }
        LocalDateTime now = LocalDateTime.now();
        CreditLoanOverdueStats stats = repayScheduleMapper.selectOverdueStatsByCustomerId(customerId, now);
        if (stats == null) {
            return value;
        }
        long scheduleCount = stats.getOverdueScheduleCount() == null ? 0L : stats.getOverdueScheduleCount();
        long loanCount = stats.getOverdueLoanCount() == null ? 0L : stats.getOverdueLoanCount();
        long maxOverdueDays = 0L;
        if (scheduleCount > 0 && stats.getEarliestOverdueDueDate() != null) {
            maxOverdueDays = Math.max(0L, ChronoUnit.DAYS.between(stats.getEarliestOverdueDueDate(), now));
        }
        value.put("overdueScheduleCount", scheduleCount);
        value.put("overdueAmount", zeroIfNull(stats.getOverdueAmount()));
        value.put("overdueLoanCount", loanCount);
        value.put("maxOverdueDays", maxOverdueDays);
        value.put("earliestOverdueDueDate", stats.getEarliestOverdueDueDate());
        value.put("lastRepaymentTime", stats.getLastRepaymentTime());
        value.put("overdueFlag", scheduleCount > 0 || loanCount > 0);
        return value;
    }

    private Map<String, Object> lineUsage(CreditLine line) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("lineId", line.getLineId());
        value.put("creditContractId", line.getCreditContractId());
        value.put("totalAmount", line.getTotalAmount());
        value.put("usedAmount", line.getUsedAmount());
        value.put("availableAmount", line.getAvailableAmount());
        value.put("frozenAmount", line.getFrozenAmount());
        value.put("currency", line.getCurrency());
        value.put("bizStatus", line.getBizStatus());
        value.put("version", line.getVersion());
        BigDecimal used = zeroIfNull(line.getUsedAmount());
        BigDecimal total = zeroIfNull(line.getTotalAmount());
        value.put("usageRate", total.compareTo(BigDecimal.ZERO) > 0
            ? used.divide(total, 4, RoundingMode.HALF_UP) : BigDecimal.ZERO);
        return value;
    }

    private Map<String, Object> kycContext(Long customerId, CreditApply sourceApply) {
        Map<String, Object> value = new LinkedHashMap<>();
        CreditCustomer customer = customerId == null || customerMapper == null ? null
            : customerMapper.selectLatestByCustomerId(customerId);
        String kycStatus = null;
        Long applyId = sourceApply == null ? null : sourceApply.getApplyId();
        if (applyId != null && identityVerificationService != null) {
            kycStatus = identityVerificationService.currentKycStatus(applyId);
        }
        value.put("kycStatus", kycStatus == null && customer != null ? customer.getProcessStatus() : kycStatus);
        value.put("kycLevel", customer == null ? null : customer.getKycLevel());
        value.put("kycCompletedTime", customer == null ? null : customer.getKycCompletedTime());
        value.put("customerProcessStatus", customer == null ? null : customer.getProcessStatus());
        return value;
    }

    private Map<String, Object> deviceContext(LoanApply apply, CreditApply sourceApply) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("currentDeviceId", StringUtils.isNotBlank(apply.getDeviceId())
            ? apply.getDeviceId() : sourceApply == null ? null : sourceApply.getDeviceId());
        Long applyId = sourceApply == null ? null : sourceApply.getApplyId();
        List<CreditCustomerDevice> devices = applyId == null || deviceMapper == null ? null
            : deviceMapper.selectByApplyId(applyId);
        if (devices == null || devices.isEmpty()) {
            value.put("deviceCount", 0);
            return value;
        }
        CreditCustomerDevice device = devices.get(devices.size() - 1);
        value.put("deviceCount", devices.size());
        value.put("deviceHash", device.getDeviceHash());
        value.put("brand", device.getBrand());
        value.put("model", device.getModel());
        value.put("os", device.getOs());
        value.put("osVersion", device.getOsVersion());
        value.put("rooted", device.getRooted());
        value.put("emulator", device.getEmulator());
        value.put("proxyFlag", device.getProxyFlag());
        value.put("sensorConsistent", device.getSensorConsistent());
        value.put("captureVersion", device.getCaptureVersion());
        value.put("missingReason", device.getMissingReason());
        value.put("deviceRiskSummary", device.getDeviceRiskSummary());
        value.put("networkType", device.getNetworkType());
        value.put("appVersion", device.getAppVersion());
        value.put("ipPresent", StringUtils.isNotBlank(device.getIp()));
        return value;
    }

    private Map<String, Object> storeContext(LoanApply apply, CreditApply sourceApply) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("applyChannel", sourceApply != null && StringUtils.isNotBlank(sourceApply.getApplyChannel())
            ? sourceApply.getApplyChannel() : apply.getApplyChannel());
        value.put("partnerReqNo", StringUtils.isNotBlank(apply.getPartnerReqNo())
            ? apply.getPartnerReqNo() : sourceApply == null ? null : sourceApply.getPartnerReqNo());
        if (sourceApply != null) {
            value.put("mallOrderNo", sourceApply.getMallOrderNo());
            value.put("goodsId", sourceApply.getGoodsId());
            value.put("goodsName", sourceApply.getGoodsName());
            value.put("downPayment", sourceApply.getDownPayment());
            value.put("installmentTerm", sourceApply.getApplyTerm());
            BigDecimal applyAmount = sourceApply.getApplyAmount();
            BigDecimal downPayment = sourceApply.getDownPayment();
            value.put("goodsPrice", applyAmount != null && downPayment != null
                ? applyAmount.add(downPayment) : applyAmount);
            if (value.get("mallOrderNo") == null && StringUtils.isNotBlank(apply.getPartnerReqNo())) {
                value.put("mallOrderNo", apply.getPartnerReqNo());
            }
            enrichStoreEmployeeContext(value, sourceApply);
        }
        return value;
    }

    private Map<String, Object> creditStoreContext(CreditApply sourceApply, RemoteApplyMessage message) {
        Map<String, Object> value = new LinkedHashMap<>();
        if (sourceApply != null) {
            value.put("applyChannel", sourceApply.getApplyChannel());
            value.put("partnerReqNo", sourceApply.getPartnerReqNo());
            value.put("mallOrderNo", sourceApply.getMallOrderNo());
            value.put("goodsId", sourceApply.getGoodsId());
            value.put("goodsName", sourceApply.getGoodsName());
            value.put("downPayment", sourceApply.getDownPayment());
            value.put("installmentTerm", sourceApply.getApplyTerm());
            BigDecimal applyAmount = sourceApply.getApplyAmount();
            BigDecimal downPayment = sourceApply.getDownPayment();
            value.put("goodsPrice", applyAmount != null && downPayment != null
                ? applyAmount.add(downPayment) : applyAmount);
            enrichStoreEmployeeContext(value, sourceApply);
        }
        if (message != null && message.getApplyInfo() != null) {
            if (value.get("mallOrderNo") == null) {
                value.put("mallOrderNo", message.getApplyInfo().getMallOrderNo());
            }
            if (value.get("goodsId") == null) {
                value.put("goodsId", message.getApplyInfo().getGoodsId());
            }
            if (value.get("goodsName") == null) {
                value.put("goodsName", message.getApplyInfo().getGoodsName());
            }
            if (value.get("downPayment") == null) {
                value.put("downPayment", message.getApplyInfo().getDownPayment());
            }
            if (value.get("goodsPrice") == null) {
                value.put("goodsPrice", message.getApplyInfo().getGoodsPrice());
            }
        }
        return value;
    }

    private void enrichStoreEmployeeContext(Map<String, Object> value, CreditApply sourceApply) {
        Map<String, Object> payload = loadPayload(sourceApply.getApplyId());
        if (payload == null) {
            return;
        }
        putIfPresent(value, payload, "storeId", "storeId", "store_id");
        putIfPresent(value, payload, "storeNo", "storeNo", "store_no");
        putIfPresent(value, payload, "storeName", "storeName", "store_name");
        putIfPresent(value, payload, "merchantId", "merchantId", "merchant_id");
        putIfPresent(value, payload, "merchantName", "merchantName", "merchant_name");
        putIfPresent(value, payload, "employeeId", "employeeId", "employee_id", "handlerId", "staffId");
        putIfPresent(value, payload, "employeeNo", "employeeNo", "employee_no", "staffNo");
        putIfPresent(value, payload, "employeeName", "employeeName", "employee_name", "handlerName", "staffName");
        putIfPresent(value, payload, "salespersonId", "salespersonId", "salesperson_id", "salesId");
        putIfPresent(value, payload, "salespersonName", "salespersonName", "salesperson_name", "salesName");
        putIfPresent(value, payload, "operateTime", "operateTime", "operationTime", "submitTime", "operate_time");
        putIfPresent(value, payload, "batchKey", "batchKey", "batchNo", "batchId", "batch_key");
        putIfPresent(value, payload, "keyFieldEditCount", "keyFieldEditCount", "keyFieldEdits",
            "fieldChangeCount");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadPayload(Long applyId) {
        if (applyId == null || payloadMapper == null) {
            return null;
        }
        CreditApplyPayload payload = payloadMapper.selectLatestByApplyId(applyId);
        if (payload == null || StringUtils.isBlank(payload.getPayload())) {
            return null;
        }
        try {
            return snapshotJsonMapper.readValue(payload.getPayload(), Map.class);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private void putIfPresent(Map<String, Object> target, Map<String, Object> payload,
                              String targetKey, String... sourceKeys) {
        Object value = findFirst(payload, sourceKeys);
        if (value != null) {
            target.put(targetKey, value);
        }
    }

    private Object findFirst(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            Object value = payload.get(key);
            if (value != null) {
                return value;
            }
        }
        Object applyInfo = payload.get("applyInfo");
        if (applyInfo instanceof Map<?, ?> nested) {
            for (String key : keys) {
                Object value = nested.get(key);
                if (value != null) {
                    return value;
                }
            }
        }
        return null;
    }

    private Map<String, Object> contactSummary(CreditApply sourceApply) {
        Map<String, Object> value = new LinkedHashMap<>();
        Long applyId = sourceApply == null ? null : sourceApply.getApplyId();
        List<CreditCustomerContact> contacts = applyId == null || contactMapper == null ? null
            : contactMapper.selectByApplyId(applyId);
        List<String> roles = new ArrayList<>();
        int existing = 0;
        int informed = 0;
        if (contacts != null) {
            for (CreditCustomerContact contact : contacts) {
                if (contact == null) {
                    continue;
                }
                if (StringUtils.isNotBlank(contact.getContactRole()) && !roles.contains(contact.getContactRole())) {
                    roles.add(contact.getContactRole());
                }
                if ("1".equals(contact.getExistingCustomerFlag())) {
                    existing++;
                }
                if ("1".equals(contact.getInformedFlag())) {
                    informed++;
                }
            }
        }
        value.put("contactCount", contacts == null ? 0 : contacts.size());
        value.put("contactRoles", roles);
        value.put("existingCustomerCount", existing);
        value.put("informedCount", informed);
        return value;
    }

    private Map<String, Object> loanApplication(LoanApply apply) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("loanApplyId", apply.getLoanApplyId());
        value.put("applyNo", apply.getApplyNo());
        value.put("loanAmount", apply.getLoanAmount());
        value.put("loanTerm", apply.getLoanTerm());
        value.put("interestRate", apply.getInterestRate());
        value.put("currency", apply.getCurrency());
        value.put("repayMethod", apply.getRepayMethod());
        value.put("purpose", apply.getPurpose());
        value.put("applyChannel", apply.getApplyChannel());
        value.put("deviceId", apply.getDeviceId());
        value.put("partnerReqNo", apply.getPartnerReqNo());
        value.put("loanRequestId", apply.getLoanRequestId());
        return value;
    }

    private BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /**
     * 构造额度调整决策快照，固定合同、额度账户、当前额度与目标额度。
     *
     * @param contract    授信合同
     * @param line        额度账户
     * @param targetAmount 目标额度
     * @param reason      调整原因
     * @param requestId   额度调整请求号
     * @param source      触发来源
     * @return 额度调整风险决策请求
     */
    public static RemoteRiskDecisionBo limitAdjustSnapshot(CreditContract contract, CreditLine line,
                                                           BigDecimal targetAmount, String reason,
                                                           String requestId, String source) {
        if (contract == null || line == null) {
            throw new ServiceException("额度调整风险上下文不完整,必须存在授信合同与额度账户");
        }
        if (StringUtils.isBlank(requestId)) {
            throw new ServiceException("额度调整请求号不能为空");
        }
        if (targetAmount == null || targetAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("额度调整目标额度不能为空且不能小于零");
        }
        if (!Objects.equals(contract.getContractId(), line.getCreditContractId())
            || !Objects.equals(contract.getCustomerId(), line.getCustomerId())) {
            throw new ServiceException("额度调整风险上下文不一致:合同与额度账户归属不匹配");
        }
        String normalizedSource = StringUtils.isBlank(source) ? "SYSTEM" : source.trim();
        RemoteRiskDecisionBo request = baseRequest("LIMIT_ADJUST", line.getLineId(), contract.getContractNo(),
            contract.getCustomerId(), contract.getProductId(), normalizedSource, requestId.trim(),
            LocalDateTime.now());
        request.setRequestId(requestId.trim());
        Map<String, Object> snapshot = request.getContextSnapshot();
        snapshot.put("contractId", contract.getContractId());
        snapshot.put("contractNo", contract.getContractNo());
        snapshot.put("creditContractId", contract.getContractId());
        snapshot.put("lineId", line.getLineId());
        snapshot.put("creditAccountId", line.getLineId());
        snapshot.put("customerId", contract.getCustomerId());
        snapshot.put("productId", contract.getProductId());
        snapshot.put("currency", StringUtils.isNotBlank(line.getCurrency())
            ? line.getCurrency() : contract.getCurrency());
        snapshot.put("currentAmount", line.getTotalAmount());
        snapshot.put("currentLimit", line.getTotalAmount());
        snapshot.put("targetAmount", targetAmount);
        snapshot.put("targetLimit", targetAmount);
        snapshot.put("usedAmount", line.getUsedAmount());
        snapshot.put("availableAmount", line.getAvailableAmount());
        snapshot.put("frozenAmount", line.getFrozenAmount());
        snapshot.put("lineStatus", line.getBizStatus());
        snapshot.put("contractStatus", contract.getBizStatus());
        snapshot.put("reason", reason);
        snapshot.put("source", normalizedSource);
        snapshot.put("offlineDataVersion", OFFLINE_DATA_VERSION);
        snapshot.put("creditContract", contractSnapshot(contract));
        snapshot.put("creditLine", lineSnapshot(line));
        request.getExtensions().put("contextVersion", LIMIT_ADJUST_CONTEXT_VERSION);
        request.getExtensions().put("source", normalizedSource);
        request.getExtensions().put("actionRequestId", requestId.trim());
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

    private static Map<String, Object> contractSnapshot(CreditContract contract) {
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

    private static Map<String, Object> lineSnapshot(CreditLine line) {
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
