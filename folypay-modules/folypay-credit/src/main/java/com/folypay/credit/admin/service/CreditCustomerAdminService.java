package com.folypay.credit.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.admin.domain.vo.CreditCustomerAdminDetailVo;
import com.folypay.credit.admin.domain.vo.CreditCustomerListItemVo;
import com.folypay.credit.admin.domain.vo.CreditCustomerSensitiveVo;
import com.folypay.credit.admin.support.CreditAdminActor;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditCustomerAddress;
import com.folypay.credit.domain.CreditCustomerBank;
import com.folypay.credit.domain.CreditCustomerBuro;
import com.folypay.credit.domain.CreditCustomerConsent;
import com.folypay.credit.domain.CreditCustomerContact;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.domain.CreditCustomerDocument;
import com.folypay.credit.domain.CreditCustomerEmployment;
import com.folypay.credit.domain.CreditCustomerFinance;
import com.folypay.credit.domain.CreditCustomerGuarantor;
import com.folypay.credit.domain.CreditCustomerVerification;
import com.folypay.credit.domain.bo.CreditCustomerBo;
import com.folypay.credit.domain.vo.CreditCustomerVo;
import com.folypay.credit.domain.vo.CreditCustomerBankVo;
import com.folypay.credit.domain.vo.CreditCustomerEmploymentVo;
import com.folypay.credit.domain.vo.CreditCustomerFinanceVo;
import com.folypay.credit.domain.vo.CreditCustomerVerificationVo;
import com.folypay.credit.domain.vo.CustomerInfoVo;
import com.folypay.credit.mapper.CreditCustomerAddressMapper;
import com.folypay.credit.mapper.CreditCustomerBankMapper;
import com.folypay.credit.mapper.CreditCustomerBuroMapper;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.mapper.CreditCustomerContactMapper;
import com.folypay.credit.mapper.CreditCustomerDeviceMapper;
import com.folypay.credit.mapper.CreditCustomerDocumentMapper;
import com.folypay.credit.mapper.CreditCustomerEmploymentMapper;
import com.folypay.credit.mapper.CreditCustomerFinanceMapper;
import com.folypay.credit.mapper.CreditCustomerGuarantorMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditCustomerVerificationMapper;
import com.folypay.credit.mapper.CustomerInfoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 客户运营查询：列表按申请快照分页，详情区分稳定自然人和历史快照，敏感区独立权限。
 */
@Service
@RequiredArgsConstructor
public class CreditCustomerAdminService {

    private final CreditCustomerMapper customerMapper;
    private final CustomerInfoMapper customerInfoMapper;
    private final CreditCustomerAddressMapper addressMapper;
    private final CreditCustomerEmploymentMapper employmentMapper;
    private final CreditCustomerBankMapper bankMapper;
    private final CreditCustomerContactMapper contactMapper;
    private final CreditCustomerGuarantorMapper guarantorMapper;
    private final CreditCustomerConsentMapper consentMapper;
    private final CreditCustomerVerificationMapper verificationMapper;
    private final CreditCustomerFinanceMapper financeMapper;
    private final CreditCustomerBuroMapper buroMapper;
    private final CreditCustomerDocumentMapper documentMapper;
    private final CreditCustomerDeviceMapper deviceMapper;
    private final CreditAdminPermissionService permissionService;
    private final CreditAdminAccessLogService accessLogService;

    @Autowired(required = false)
    private CreditApplyMapper applyMapper;

    public PageResult<CreditCustomerListItemVo> page(CreditCustomerBo bo, PageQuery pageQuery) {
        boolean sensitiveSearch = StringUtils.isNotBlank(bo.getCustomerName())
            || StringUtils.isNotBlank(bo.getCurp())
            || StringUtils.isNotBlank(bo.getMobile());
        if (sensitiveSearch && !permissionService.hasAny("credit:customer:sensitive")) {
            accessLogService.record(CreditAdminActor.current(), "SENSITIVE_SEARCH_DENIED", "CREDIT_CUSTOMER", "-",
                false, "无敏感字段检索权限", null);
            throw new ServiceException("无敏感证件/姓名/手机号检索权限");
        }
        Map<String, Object> params = bo.getParams();
        LambdaQueryWrapper<CreditCustomer> wrapper = QueryBuilder.lambda(CreditCustomer.class)
            .likeIfText(CreditCustomer::getCustomerName, bo.getCustomerName())
            .eqIfText(CreditCustomer::getCustomerNo, bo.getCustomerNo())
            .eqIfText(CreditCustomer::getCurp, bo.getCurp())
            .eqIfText(CreditCustomer::getMobile, bo.getMobile())
            .eqIfPresent(CreditCustomer::getId, bo.getId())
            .eqIfPresent(CreditCustomer::getApplyId, bo.getApplyId())
            .eqIfPresent(CreditCustomer::getCustomerId, bo.getCustomerId())
            .eqIfText(CreditCustomer::getProcessStatus, bo.getProcessStatus())
            .eqIfText(CreditCustomer::getBizStatus, bo.getBizStatus())
            .eqIfText(CreditCustomer::getRegisterChannel, bo.getRegisterChannel())
            .betweenParams(CreditCustomer::getCreateTime, params, "beginTime", "endTime")
            .orderByDesc(CreditCustomer::getId)
            .build();
        Page<CreditCustomerVo> page = customerMapper.selectAdminPage(pageQuery.build(), wrapper);
        List<CreditCustomerListItemVo> rows = page.getRecords().stream().map(this::toListItem).toList();
        return PageResult.build(rows, page.getTotal());
    }

    public CreditCustomerAdminDetailVo detail(Long snapshotId) {
        CreditCustomerVo snapshot = requiredSnapshot(snapshotId);
        // 普通全景详情永不返回原始影像 URL 和外部验证原始响应。
        snapshot.setIneFrontUrl(null);
        snapshot.setIneBackUrl(null);
        snapshot.setSelfieUrl(null);
        Long applyId = snapshot.getApplyId();
        CreditCustomerAdminDetailVo vo = new CreditCustomerAdminDetailVo();
        enrichSnapshotIdentity(snapshot);
        vo.setMaster(customerInfoMapper.selectVoById(snapshot.getCustomerId()));
        vo.setAddresses(addressMapper.selectVoList(QueryBuilder.lambda(CreditCustomerAddress.class)
            .eq(CreditCustomerAddress::getApplyId, applyId).orderByAsc(CreditCustomerAddress::getId).build()));
        List<CreditCustomerEmploymentVo> employments = employmentMapper.selectVoList(
            QueryBuilder.lambda(CreditCustomerEmployment.class)
                .eq(CreditCustomerEmployment::getApplyId, applyId)
                .orderByAsc(CreditCustomerEmployment::getId).build());
        List<CreditCustomerBankVo> banks = bankMapper.selectVoList(QueryBuilder.lambda(CreditCustomerBank.class)
            .eq(CreditCustomerBank::getApplyId, applyId).orderByAsc(CreditCustomerBank::getId).build());
        List<CreditCustomerFinanceVo> finances = financeMapper.selectVoList(
            QueryBuilder.lambda(CreditCustomerFinance.class)
                .eq(CreditCustomerFinance::getApplyId, applyId)
                .orderByAsc(CreditCustomerFinance::getId).build());
        BigDecimal financeIncome = finances.stream()
            .filter(item -> "INCOME".equalsIgnoreCase(item.getFinanceType()) && item.getAmount() != null)
            .map(CreditCustomerFinanceVo::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        employments.forEach(item -> {
            if ((item.getMonthlyIncome() == null || item.getMonthlyIncome().signum() <= 0)
                && financeIncome.signum() > 0) {
                item.setMonthlyIncome(financeIncome);
            }
        });
        if (StringUtils.isBlank(snapshot.getClabe()) && !banks.isEmpty()) {
            snapshot.setClabe(banks.getFirst().getClabe());
        }
        vo.setSnapshot(snapshot);
        vo.setEmployments(employments);
        vo.setBanks(banks);
        vo.setFinances(finances);
        vo.setContacts(contactMapper.selectVoList(QueryBuilder.lambda(CreditCustomerContact.class)
            .eq(CreditCustomerContact::getApplyId, applyId).orderByAsc(CreditCustomerContact::getId).build()));
        vo.setGuarantors(guarantorMapper.selectVoList(QueryBuilder.lambda(CreditCustomerGuarantor.class)
            .eq(CreditCustomerGuarantor::getApplyId, applyId).orderByAsc(CreditCustomerGuarantor::getId).build()));
        vo.setConsents(consentMapper.selectVoList(QueryBuilder.lambda(CreditCustomerConsent.class)
            .eq(CreditCustomerConsent::getApplyId, applyId).orderByAsc(CreditCustomerConsent::getId).build()));
        List<CreditCustomerVerificationVo> verifications = verificationMapper.selectVoList(
            QueryBuilder.lambda(CreditCustomerVerification.class)
                .eq(CreditCustomerVerification::getApplyId, applyId)
                .orderByAsc(CreditCustomerVerification::getId).build());
        verifications.forEach(item -> item.setRawResponse(null));
        vo.setVerifications(verifications);
        vo.setBuros(buroMapper.selectVoList(QueryBuilder.lambda(CreditCustomerBuro.class)
            .eq(CreditCustomerBuro::getApplyId, applyId).orderByAsc(CreditCustomerBuro::getId).build()));
        vo.setDocuments(documentMapper.selectVoList(QueryBuilder.lambda(CreditCustomerDocument.class)
            .eq(CreditCustomerDocument::getApplyId, applyId).orderByAsc(CreditCustomerDocument::getId).build()));
        vo.setDevices(deviceMapper.selectVoList(QueryBuilder.lambda(CreditCustomerDevice.class)
            .eq(CreditCustomerDevice::getApplyId, applyId).orderByAsc(CreditCustomerDevice::getId).build()));
        return vo;
    }

    /**
     * 敏感详情仅由具备 credit:customer:sensitive 的控制器入口调用，读取前记录访问审计。
     */
    public CreditCustomerSensitiveVo sensitiveDetail(Long snapshotId, String actorId) {
        CreditCustomerVo snapshot = requiredSnapshot(snapshotId);
        accessLogService.record(actorId, "VIEW_SENSITIVE_CUSTOMER", "CREDIT_CUSTOMER",
            String.valueOf(snapshotId), true, "查看客户敏感证件、账号与影像", null);
        CreditCustomerSensitiveVo vo = new CreditCustomerSensitiveVo();
        vo.setSnapshot(snapshot);
        vo.setDocuments(documentMapper.selectVoList(QueryBuilder.lambda(CreditCustomerDocument.class)
            .eq(CreditCustomerDocument::getApplyId, snapshot.getApplyId())
            .orderByAsc(CreditCustomerDocument::getId).build()));
        vo.setVerifications(verificationMapper.selectVoList(QueryBuilder.lambda(CreditCustomerVerification.class)
            .eq(CreditCustomerVerification::getApplyId, snapshot.getApplyId())
            .orderByAsc(CreditCustomerVerification::getId).build()));
        return vo;
    }

    private CreditCustomerVo requiredSnapshot(Long snapshotId) {
        CreditCustomerVo snapshot = snapshotId == null ? null : customerMapper.selectAdminById(snapshotId);
        if (snapshot == null) {
            throw new ServiceException("客户档案不存在或无权访问");
        }
        return snapshot;
    }

    private CreditCustomerListItemVo toListItem(CreditCustomerVo source) {
        enrichSnapshotIdentity(source);
        CreditCustomerListItemVo vo = new CreditCustomerListItemVo();
        vo.setId(source.getId());
        vo.setApplyId(source.getApplyId());
        vo.setCustomerId(source.getCustomerId());
        vo.setCustomerNo(source.getCustomerNo());
        vo.setCustomerName(source.getCustomerName());
        vo.setCurp(source.getCurp());
        vo.setMobile(source.getMobile());
        vo.setProcessStatus(source.getProcessStatus());
        vo.setBizStatus(source.getBizStatus());
        vo.setRegisterChannel(source.getRegisterChannel());
        vo.setKycLevel(source.getKycLevel());
        vo.setCreateTime(source.getCreateTime());
        return vo;
    }

    private void enrichSnapshotIdentity(CreditCustomerVo snapshot) {
        if (StringUtils.isBlank(snapshot.getCustomerNo()) && snapshot.getCustomerId() != null) {
            snapshot.setCustomerNo("C" + snapshot.getCustomerId());
        }
        if (StringUtils.isBlank(snapshot.getRegisterChannel()) && snapshot.getApplyId() != null && applyMapper != null) {
            CreditApply apply = applyMapper.selectById(snapshot.getApplyId());
            if (apply != null) {
                snapshot.setRegisterChannel(StringUtils.blankToDefault(apply.getApplyChannel(), "MALL"));
            }
        }
    }
}
