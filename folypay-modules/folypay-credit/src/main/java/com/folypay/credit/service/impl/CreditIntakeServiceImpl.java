package com.folypay.credit.service.impl;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.core.InstallmentProductResolver;
import com.folypay.credit.api.domain.RemoteInstallmentIntakeBo;
import tools.jackson.databind.json.JsonMapper;
import com.folypay.credit.api.domain.apply.AddressInfo;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.BankInfo;
import com.folypay.credit.api.domain.apply.BuroInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.DeviceInfo;
import com.folypay.credit.api.domain.apply.DocumentInfo;
import com.folypay.credit.api.domain.apply.EmploymentInfo;
import com.folypay.credit.api.domain.apply.FinanceInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyPayload;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditCustomerAddress;
import com.folypay.credit.domain.CreditCustomerBank;
import com.folypay.credit.domain.CreditCustomerBuro;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.domain.CreditCustomerDocument;
import com.folypay.credit.domain.CreditCustomerEmployment;
import com.folypay.credit.domain.CreditInstallmentIntake;
import com.folypay.credit.domain.CustomerInfo;
import com.folypay.credit.enums.CustomerBizStatusEnum;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditApplyPayloadMapper;
import com.folypay.credit.mapper.CreditCustomerAddressMapper;
import com.folypay.credit.mapper.CreditCustomerBankMapper;
import com.folypay.credit.mapper.CreditCustomerBuroMapper;
import com.folypay.credit.mapper.CreditCustomerDeviceMapper;
import com.folypay.credit.mapper.CreditCustomerDocumentMapper;
import com.folypay.credit.mapper.CreditCustomerEmploymentMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditInstallmentIntakeMapper;
import com.folypay.credit.service.ICreditDeviceSignalService;
import com.folypay.credit.service.ICreditIntakeExtraService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditIntakeService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.ICustomerInfoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 授信申请进件受理 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class CreditIntakeServiceImpl implements ICreditIntakeService {

    private final ICustomerInfoService customerInfoService;
    private final CreditApplyMapper applyMapper;
    private final CreditCustomerMapper customerMapper;
    private final CreditApplyPayloadMapper payloadMapper;
    private final CreditInstallmentIntakeMapper installmentIntakeMapper;
    private final CreditCustomerEmploymentMapper employmentMapper;
    private final CreditCustomerAddressMapper addressMapper;
    private final CreditCustomerBankMapper bankMapper;
    private final CreditCustomerDocumentMapper documentMapper;
    private final CreditCustomerDeviceMapper deviceMapper;
    private final CreditCustomerBuroMapper buroMapper;
    private final JsonMapper jsonMapper;
    private final ICreditIntakeExtraService extraService;
    private final ICreditOutboxEventService outboxService;
    private final CreditRiskDecisionService riskDecisionService;
    private final CreditFlowChainExecutor flowChainExecutor;
    private final IBizStatusLogService bizStatusLogService;
    private final InstallmentProductResolver installmentProductResolver;

    @Autowired(required = false)
    private CreditApplyVersionMapper creditApplyVersionMapper;

    @Autowired(required = false)
    private ICreditDeviceSignalService deviceSignalService;

    /**
     * 进件受理主流程
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteApplyResult applyCredit(RemoteApplyMessage message) {
        ApplyHeader header = message.getHeader();
        CustomerBasicInfo basic = message.getCustomerInfo();

        // 1. 幂等校验: 按请求流水号查重, 重复进件返回首次受理结果
        CreditApplyPayload existPayload = payloadMapper.lambda()
            .eq(CreditApplyPayload::getSeqNo, header.getSeqNo())
            .one();
        if (existPayload != null) {
            CreditApply existApply = applyMapper.selectById(existPayload.getApplyId());
            return RemoteApplyResult.accepted(existPayload.getApplyId(),
                existApply != null ? existApply.getApplyNo() : null, existPayload.getCustomerId(), true);
        }

        // 2. 自然人复用/建档(证件号码唯一)
        CustomerInfo customerInfo = customerInfoService.reuseOrCreate(basic);
        Long customerId = customerInfo.getCustomerId();

        // 分期申请由信贷域按数据库产品配置自动选择产品
        ApplyInfo applyInfo = message.getApplyInfo();
        if (applyInfo != null && (applyInfo.getProductId() == null || applyInfo.getProductId() <= 0)) {
            applyInfo.setProductId(installmentProductResolver.resolve(applyInfo.getCurrency(),
                applyInfo.getApplyAmount(), applyInfo.getApplyTerm()).getProductId());
        }

        // 3. 创建授信申请
        Long applyId = IdWorker.getId();
        CreditApply apply = buildApply(message, applyId, customerId);
        applyMapper.insert(apply);

        // 4. 创建业务客户档案头(1+N主从的"1")
        CreditCustomer customer = buildCustomerHead(message, applyId, customerId);
        customerMapper.insert(customer);

        // 5. 分类型明细落库(统一冗余身份字段)
        saveEmployments(message, applyId, customerId);
        saveAddresses(message, applyId, customerId);
        saveBanks(message, applyId, customerId);
        saveDocuments(message, applyId, customerId);
        saveDevice(message, applyId, customerId);
        saveBuro(message, applyId, customerId);
        // 扩展分区: 授权、联系人、担保人、收入与负债
        extraService.saveExtras(message, applyId, customerId);

        // 6. 原始报文快照
        CreditApplyPayload payload = new CreditApplyPayload();
        payload.setApplyId(applyId);
        payload.setCustomerId(customerId);
        payload.setSeqNo(header.getSeqNo());
        payload.setPartnerReqNo(header.getPartnerReqNo());
        payload.setPayload(jsonMapper.writeValueAsString(message));
        payload.setReceiveTime(LocalDateTime.now());
        payloadMapper.insert(payload);

        // 7. 实际执行授信进件快照链，再固定风险请求；不在credit重复名单、反欺诈或额度决策
        CreditFlowContext flowContext = new CreditFlowContext();
        flowContext.setBizType("CREDIT");
        flowContext.setBizId(applyId);
        flowContext.setBizNo(apply.getApplyNo());
        flowContext.setCreditApply(apply);
        flowContext.setCustomer(customer);
        flowContext.getVariables().put("documentCount",
            message.getDocuments() == null ? 0 : message.getDocuments().size());
        flowChainExecutor.execute(CreditFlowChainExecutor.CREDIT_CHAIN, flowContext);
        bizStatusLogService.recordTransition("CREDIT", applyId, apply.getApplyNo(),
            null, apply.getProcessStatus(), null, apply.getBizStatus(),
            "CREDIT_INTAKE", header.getChannel(), null, header.getSeqNo());

        // 8. 同事务保存固定风险请求；即时触发仅发生在本地事务成功提交后
        CreditOutboxEvent outbox = outboxService.enqueueCreditDecision(apply, message);
        try {
            riskDecisionService.triggerAfterCommit(outbox.getOutboxId());
        } catch (RuntimeException exception) {
            // 已受理进件不因即时触发异常回滚，SnailJob继续使用同一Outbox补偿
            log.warn("授信进件提交后即时风险触发失败,applyNo={}", apply.getApplyNo(), exception);
        }

        return RemoteApplyResult.accepted(applyId, apply.getApplyNo(), customerId, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteApplyResult submitInstallmentIntake(RemoteInstallmentIntakeBo request) {
        if (request == null || StringUtils.isBlank(request.getRequestId()) || request.getPayload() == null
            || request.getPayload().getHeader() == null || request.getPayload().getApplyInfo() == null
            || request.getPayload().getCustomerInfo() == null) {
            throw new ServiceException("正式提交请求或资料报文不完整");
        }
        CreditApply apply = applyMapper.lambda().eq(CreditApply::getApplyNo, request.getCreditApplyNo())
            .eq(CreditApply::getMallOrderNo, request.getMallOrderNo())
            .eq(CreditApply::getCustomerId, request.getCustomerId()).one();
        if (apply == null) {
            throw new ServiceException("授信申请或客户归属不匹配");
        }
        if (isVersionedApply(apply.getApplyId())) {
            throw new ServiceException("版本化授信申请必须使用正式版本提交入口");
        }
        String payloadJson = jsonMapper.writeValueAsString(request.getPayload());
        String requestHash = DigestUtil.sha256Hex(String.join("|", request.getRequestId(), request.getMallOrderNo(),
            request.getCreditApplyNo(), String.valueOf(request.getCustomerId()), payloadJson));
        CreditInstallmentIntake duplicate = installmentIntakeMapper.lambda()
            .eq(CreditInstallmentIntake::getRequestId, request.getRequestId()).one();
        if (duplicate != null) {
            if (!Objects.equals(duplicate.getRequestHash(), requestHash)
                || !Objects.equals(duplicate.getApplyId(), apply.getApplyId())) {
                throw new ServiceException("相同正式提交请求号的请求要素不一致");
            }
            return installmentResult(apply, request.getRequestId(), true);
        }
        if (!GrantBizStatusEnum.APPLYING.getCode().equals(apply.getBizStatus())) {
            throw new ServiceException("申请已生效、已签约或已终结，禁止普通资料变更");
        }
        String payloadOrderNo = request.getPayload().getApplyInfo().getMallOrderNo();
        if (StringUtils.isNotBlank(payloadOrderNo) && !request.getMallOrderNo().equals(payloadOrderNo)) {
            throw new ServiceException("正式资料中的商城订单归属不一致");
        }

        CreditApply updated = buildApply(request.getPayload(), apply.getApplyId(), apply.getCustomerId());
        updated.setApplyNo(apply.getApplyNo());
        updated.setMallOrderNo(apply.getMallOrderNo());
        updated.setProductId(apply.getProductId());
        applyMapper.updateById(updated);
        CreditCustomer current = customerMapper.lambda().eq(CreditCustomer::getApplyId, apply.getApplyId()).one();
        if (current == null) {
            throw new ServiceException("原申请客户档案不存在");
        }
        CreditCustomer customer = mergeCustomerHead(current, request.getPayload(), apply);
        customerMapper.updateById(customer);
        clearCurrentPartitions(apply.getApplyId());
        saveEmployments(request.getPayload(), apply.getApplyId(), apply.getCustomerId());
        saveAddresses(request.getPayload(), apply.getApplyId(), apply.getCustomerId());
        saveBanks(request.getPayload(), apply.getApplyId(), apply.getCustomerId());
        saveDocuments(request.getPayload(), apply.getApplyId(), apply.getCustomerId());
        saveDevice(request.getPayload(), apply.getApplyId(), apply.getCustomerId());
        saveBuro(request.getPayload(), apply.getApplyId(), apply.getCustomerId());
        extraService.replaceExtras(request.getPayload(), apply.getApplyId(), apply.getCustomerId());

        CreditInstallmentIntake intake = new CreditInstallmentIntake();
        intake.setIntakeId(IdWorker.getId());
        intake.setRequestId(request.getRequestId());
        intake.setApplyId(apply.getApplyId());
        intake.setMallOrderNo(apply.getMallOrderNo());
        intake.setCustomerId(apply.getCustomerId());
        intake.setRequestHash(requestHash);
        intake.setPayloadJson(payloadJson);
        intake.setReceiveTime(LocalDateTime.now());
        intake.setVersion(0);
        installmentIntakeMapper.insert(intake);
        bizStatusLogService.recordTransition("CREDIT", apply.getApplyId(), apply.getApplyNo(),
            apply.getProcessStatus(), updated.getProcessStatus(), apply.getBizStatus(), updated.getBizStatus(),
            "INSTALLMENT_FORMAL_SUBMIT", request.getPayload().getHeader().getChannel(), null, request.getRequestId());
        return installmentResult(apply, request.getRequestId(), false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveVersionedProfile(RemoteApplyMessage message, CreditApply apply, boolean replace) {
        if (message == null || apply == null || message.getCustomerInfo() == null) {
            throw new ServiceException("版本化授信客户资料不完整");
        }
        CreditCustomer current = customerMapper.lambda().eq(CreditCustomer::getApplyId, apply.getApplyId()).one();
        CreditCustomer customer = mergeCustomerHead(current, message, apply);
        if (current == null) {
            customerMapper.insert(customer);
        } else {
            customerMapper.updateById(customer);
        }
        if (replace) {
            clearCurrentPartitions(apply.getApplyId());
        }
        saveEmployments(message, apply.getApplyId(), apply.getCustomerId());
        saveAddresses(message, apply.getApplyId(), apply.getCustomerId());
        saveBanks(message, apply.getApplyId(), apply.getCustomerId());
        saveDocuments(message, apply.getApplyId(), apply.getCustomerId());
        saveDevice(message, apply.getApplyId(), apply.getCustomerId());
        saveBuro(message, apply.getApplyId(), apply.getCustomerId());
        if (replace) {
            extraService.replaceExtras(message, apply.getApplyId(), apply.getCustomerId());
        } else {
            extraService.saveExtras(message, apply.getApplyId(), apply.getCustomerId());
        }
    }

    @Override
    public RemoteApplyResult getInstallmentIntake(String mallOrderNo, String creditApplyNo, Long customerId,
                                                  String requestId) {
        CreditApply apply = applyMapper.lambda().eq(CreditApply::getApplyNo, creditApplyNo)
            .eq(CreditApply::getMallOrderNo, mallOrderNo).eq(CreditApply::getCustomerId, customerId).one();
        if (apply == null) {
            return null;
        }
        CreditInstallmentIntake intake = installmentIntakeMapper.lambda()
            .eq(CreditInstallmentIntake::getRequestId, requestId)
            .eq(CreditInstallmentIntake::getApplyId, apply.getApplyId()).one();
        return intake == null ? null : installmentResult(apply, requestId, true);
    }

    private RemoteApplyResult installmentResult(CreditApply apply, String requestId, boolean duplicated) {
        RemoteApplyResult result = RemoteApplyResult.accepted(apply.getApplyId(), apply.getApplyNo(),
            apply.getCustomerId(), duplicated);
        result.setRequestId(requestId);
        result.setStatus(duplicated ? "DUPLICATE" : "SUBMITTED");
        return result;
    }

    private void clearCurrentPartitions(Long applyId) {
        employmentMapper.delete(Wrappers.lambdaQuery(CreditCustomerEmployment.class)
            .eq(CreditCustomerEmployment::getApplyId, applyId));
        addressMapper.delete(Wrappers.lambdaQuery(CreditCustomerAddress.class)
            .eq(CreditCustomerAddress::getApplyId, applyId));
        bankMapper.delete(Wrappers.lambdaQuery(CreditCustomerBank.class)
            .eq(CreditCustomerBank::getApplyId, applyId));
        documentMapper.delete(Wrappers.lambdaQuery(CreditCustomerDocument.class)
            .eq(CreditCustomerDocument::getApplyId, applyId));
        deviceMapper.delete(Wrappers.lambdaQuery(CreditCustomerDevice.class)
            .eq(CreditCustomerDevice::getApplyId, applyId));
        buroMapper.delete(Wrappers.lambdaQuery(CreditCustomerBuro.class)
            .eq(CreditCustomerBuro::getApplyId, applyId));
    }

    private boolean isVersionedApply(Long applyId) {
        return creditApplyVersionMapper != null && creditApplyVersionMapper.selectCount(
            Wrappers.<CreditApplyVersion>lambdaQuery().eq(CreditApplyVersion::getApplyId, applyId)) > 0;
    }

    private CreditApply buildApply(RemoteApplyMessage message, Long applyId, Long customerId) {
        ApplyHeader header = message.getHeader();
        ApplyInfo applyInfo = message.getApplyInfo();
        DeviceInfo device = message.getDevice();
        BuroInfo buro = message.getBuro();
        CreditApply apply = new CreditApply();
        apply.setApplyId(applyId);
        apply.setApplyNo("CA" + applyId);
        apply.setCustomerId(customerId);
        apply.setProductId(applyInfo.getProductId());
        apply.setApplyAmount(applyInfo.getApplyAmount());
        apply.setCurrency(StringUtils.isNotBlank(applyInfo.getCurrency()) ? applyInfo.getCurrency() : "MXN");
        apply.setApplyTerm(applyInfo.getApplyTerm());
        apply.setPurpose(applyInfo.getPurpose());
        // 分期场景: 申请额度 = 商品价格 - 首付, 授信提交时确定
        applyInstallment(apply, applyInfo);
        apply.setApplyChannel(header.getChannel());
        apply.setPartnerReqNo(header.getPartnerReqNo());
        if (device != null) {
            apply.setApplyIp(device.getIp());
            apply.setDeviceId(device.getDeviceId());
        }
        if (buro != null) {
            apply.setBuroScore(buro.getBuroScore());
        }
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        return apply;
    }

    /**
     * 分期场景申请额度处理: 记录首付与商品关联, 并按「商品价格 - 首付」确定申请额度
     */
    private void applyInstallment(CreditApply apply, ApplyInfo applyInfo) {
        if (applyInfo.getGoodsPrice() == null) {
            return;
        }
        BigDecimal downPayment = applyInfo.getDownPayment() != null ? applyInfo.getDownPayment() : BigDecimal.ZERO;
        if (downPayment.compareTo(applyInfo.getGoodsPrice()) >= 0) {
            throw new ServiceException("首付金额不能大于或等于商品价格");
        }
        apply.setDownPayment(downPayment);
        apply.setGoodsId(applyInfo.getGoodsId());
        apply.setGoodsName(applyInfo.getGoodsName());
        apply.setMallOrderNo(applyInfo.getMallOrderNo());
        apply.setApplyAmount(applyInfo.getGoodsPrice().subtract(downPayment));
    }

    private CreditCustomer mergeCustomerHead(CreditCustomer current, RemoteApplyMessage message, CreditApply apply) {
        CreditCustomer customer = buildCustomerHead(message, apply.getApplyId(), apply.getCustomerId());
        if (current == null) {
            return customer;
        }
        customer.setId(current.getId());
        if (StringUtils.isNotBlank(current.getProcessStatus())) {
            customer.setProcessStatus(current.getProcessStatus());
        }
        if (StringUtils.isNotBlank(current.getBizStatus())) {
            customer.setBizStatus(current.getBizStatus());
        }
        if (StringUtils.isNotBlank(current.getCustomerNo())) {
            customer.setCustomerNo(current.getCustomerNo());
        }
        if (StringUtils.isBlank(customer.getRegisterChannel())) {
            customer.setRegisterChannel(current.getRegisterChannel());
        }
        customer.setKycLevel(current.getKycLevel());
        customer.setKycCompletedTime(current.getKycCompletedTime());
        return customer;
    }

    private CreditCustomer buildCustomerHead(RemoteApplyMessage message, Long applyId, Long customerId) {
        CustomerBasicInfo basic = message.getCustomerInfo();
        BuroInfo buro = message.getBuro();
        CreditCustomer customer = new CreditCustomer();
        customer.setId(IdWorker.getId());
        customer.setApplyId(applyId);
        customer.setCustomerId(customerId);
        customer.setCustomerNo("C" + customerId);
        customer.setRegisterChannel(StringUtils.blankToDefault(message.getHeader().getChannel(), "MALL"));
        customer.setCustomerName(basic.getCustomerName());
        customer.setCurp(basic.getCurp());
        customer.setRfc(basic.getRfc());
        customer.setIne(basic.getIne());
        customer.setGender(basic.getGender());
        customer.setBirthday(basic.getBirthday() != null ? basic.getBirthday().atStartOfDay() : null);
        customer.setMobile(basic.getMobile());
        customer.setEmail(basic.getEmail());
        customer.setLang(basic.getLang());
        if (buro != null) {
            customer.setBuroScore(buro.getBuroScore());
        }
        customer.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        customer.setBizStatus(CustomerBizStatusEnum.POTENTIAL.getCode());
        return customer;
    }

    private void saveEmployments(RemoteApplyMessage message, Long applyId, Long customerId) {
        List<EmploymentInfo> list = message.getEmployments();
        if (list == null) {
            return;
        }
        CustomerBasicInfo basic = message.getCustomerInfo();
        BigDecimal financeIncome = message.getFinances() == null ? BigDecimal.ZERO
            : message.getFinances().stream()
                .filter(item -> item != null && "INCOME".equalsIgnoreCase(item.getFinanceType()))
                .map(FinanceInfo::getAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        for (EmploymentInfo item : list) {
            CreditCustomerEmployment entity = new CreditCustomerEmployment();
            entity.setApplyId(applyId);
            entity.setCustomerId(customerId);
            entity.setDocumentType(basic.getDocumentType());
            entity.setDocumentNumber(basic.getDocumentNumber());
            entity.setCustomerName(basic.getCustomerName());
            entity.setEmploymentType(item.getEmploymentType());
            entity.setEmployerName(item.getEmployerName());
            entity.setEmployerRfc(item.getEmployerRfc());
            entity.setOccupation(item.getOccupation());
            entity.setIndustry(item.getIndustry());
            entity.setMonthlyIncome(item.getMonthlyIncome() != null && item.getMonthlyIncome().signum() > 0
                ? item.getMonthlyIncome() : financeIncome);
            entity.setIncomeProofType(item.getIncomeProofType());
            entity.setSeniorityMonths(item.getSeniorityMonths());
            entity.setPayFrequency(item.getPayFrequency());
            entity.setCompanyAddress(item.getCompanyAddress());
            entity.setCompanyPhone(item.getCompanyPhone());
            employmentMapper.insert(entity);
        }
    }

    private void saveAddresses(RemoteApplyMessage message, Long applyId, Long customerId) {
        List<AddressInfo> list = message.getAddresses();
        if (list == null) {
            return;
        }
        CustomerBasicInfo basic = message.getCustomerInfo();
        for (AddressInfo item : list) {
            CreditCustomerAddress entity = new CreditCustomerAddress();
            entity.setApplyId(applyId);
            entity.setCustomerId(customerId);
            entity.setDocumentType(basic.getDocumentType());
            entity.setDocumentNumber(basic.getDocumentNumber());
            entity.setCustomerName(basic.getCustomerName());
            entity.setAddressType(item.getAddressType());
            entity.setState(item.getState());
            entity.setMunicipality(item.getMunicipality());
            entity.setColonia(item.getColonia());
            entity.setStreet(item.getStreet());
            entity.setNumExterior(item.getNumExterior());
            entity.setNumInterior(item.getNumInterior());
            entity.setPostalCode(item.getPostalCode());
            entity.setReference(item.getReference());
            entity.setYearsAtAddress(item.getYearsAtAddress());
            entity.setResidenceType(item.getResidenceType());
            addressMapper.insert(entity);
        }
    }

    private void saveBanks(RemoteApplyMessage message, Long applyId, Long customerId) {
        List<BankInfo> list = message.getBanks();
        if (list == null) {
            return;
        }
        CustomerBasicInfo basic = message.getCustomerInfo();
        for (BankInfo item : list) {
            validateClabe(item.getClabe());
            CreditCustomerBank entity = new CreditCustomerBank();
            entity.setApplyId(applyId);
            entity.setCustomerId(customerId);
            entity.setDocumentType(basic.getDocumentType());
            entity.setDocumentNumber(basic.getDocumentNumber());
            entity.setCustomerName(basic.getCustomerName());
            entity.setClabe(item.getClabe());
            entity.setBankCode(item.getBankCode());
            entity.setBankName(item.getBankName());
            entity.setAccountType(item.getAccountType());
            entity.setDebitCardNo(item.getDebitCardNo());
            bankMapper.insert(entity);
        }
    }

    private void saveDocuments(RemoteApplyMessage message, Long applyId, Long customerId) {
        List<DocumentInfo> list = message.getDocuments();
        if (list == null) {
            return;
        }
        CustomerBasicInfo basic = message.getCustomerInfo();
        for (DocumentInfo item : list) {
            CreditCustomerDocument entity = new CreditCustomerDocument();
            entity.setApplyId(applyId);
            entity.setCustomerId(customerId);
            entity.setDocumentType(basic.getDocumentType());
            entity.setDocumentNumber(basic.getDocumentNumber());
            entity.setCustomerName(basic.getCustomerName());
            entity.setDocType(item.getDocType());
            entity.setFileUrl(item.getFileUrl());
            entity.setOcrResult(item.getOcrResult());
            entity.setQualityScore(item.getQualityScore());
            entity.setAntiFakeResult(item.getAntiFakeResult());
            documentMapper.insert(entity);
        }
    }

    private void saveDevice(RemoteApplyMessage message, Long applyId, Long customerId) {
        DeviceInfo item = message.getDevice();
        if (item == null) {
            return;
        }
        CustomerBasicInfo basic = message.getCustomerInfo();
        if (deviceSignalService != null && deviceSignalService.isEnabled()) {
            deviceSignalService.receive(applyId, customerId, basic, item);
            return;
        }
        CreditCustomerDevice entity = new CreditCustomerDevice();
        entity.setApplyId(applyId);
        entity.setCustomerId(customerId);
        entity.setDocumentType(basic.getDocumentType());
        entity.setDocumentNumber(basic.getDocumentNumber());
        entity.setCustomerName(basic.getCustomerName());
        entity.setDeviceId(item.getDeviceId());
        entity.setBrand(item.getBrand());
        entity.setModel(item.getModel());
        entity.setOs(item.getOs());
        entity.setOsVersion(item.getOsVersion());
        entity.setImei(item.getImei());
        entity.setIdfa(item.getIdfa());
        entity.setGaid(item.getGaid());
        entity.setIp(item.getIp());
        entity.setLongitude(item.getLongitude());
        entity.setLatitude(item.getLatitude());
        entity.setSimOperator(item.getSimOperator());
        entity.setAppVersion(item.getAppVersion());
        entity.setRooted(boolToFlag(item.getRooted()));
        entity.setEmulator(boolToFlag(item.getEmulator()));
        entity.setProxyFlag(boolToFlag(item.getProxy()));
        entity.setSensorConsistent(sensorFlag(item.getSensorConsistent()));
        entity.setNetworkType(item.getNetworkType());
        deviceMapper.insert(entity);
    }

    private void saveBuro(RemoteApplyMessage message, Long applyId, Long customerId) {
        BuroInfo item = message.getBuro();
        if (item == null) {
            return;
        }
        CustomerBasicInfo basic = message.getCustomerInfo();
        CreditCustomerBuro entity = new CreditCustomerBuro();
        entity.setApplyId(applyId);
        entity.setCustomerId(customerId);
        entity.setDocumentType(basic.getDocumentType());
        entity.setDocumentNumber(basic.getDocumentNumber());
        entity.setCustomerName(basic.getCustomerName());
        entity.setBuroScore(item.getBuroScore());
        entity.setMop(item.getMop());
        entity.setQueryCount(item.getQueryCount());
        entity.setReportNo(item.getReportNo());
        entity.setReportUrl(item.getReportUrl());
        buroMapper.insert(entity);
    }

    private String boolToFlag(Boolean value) {
        if (value == null) {
            return "";
        }
        return value ? "1" : "0";
    }

    private String sensorFlag(Boolean value) {
        if (value == null) {
            return "";
        }
        return value ? "Y" : "N";
    }

    /**
     * 校验CLABE银行标准账号, 非空时须为18位数字
     */
    private void validateClabe(String clabe) {
        if (StringUtils.isNotBlank(clabe) && !clabe.matches("\\d{18}")) {
            throw new ServiceException("CLABE银行账号格式错误,须为18位数字");
        }
    }

}
