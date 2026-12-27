package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.RemoteCreditBehaviorEventItemBo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReceiptVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportResult;
import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditCustomerConsent;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.domain.bo.CreditBehaviorEventBatchBo;
import com.folypay.credit.domain.bo.CreditBehaviorEventItemBo;
import com.folypay.credit.domain.vo.CreditBehaviorEventReceiptVo;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.service.ICreditBehaviorEventService;
import com.folypay.credit.service.ICreditConsentService;
import com.folypay.credit.service.ICreditCustomerSignalService;
import com.folypay.credit.service.ICreditDeviceSignalService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 商城客户信号上报实现：申请归属校验、有效行为授权解析、设备保存与行为事件幂等落库。
 *
 * @author xiongdun
 * @since 2026/12/27
 */
@RequiredArgsConstructor
@Service
public class CreditCustomerSignalServiceImpl implements ICreditCustomerSignalService {

    private static final String EVENT_CONSENT_KEY = "BEHAVIOR_EVENT";

    private final CreditApplyMapper applyMapper;
    private final ICreditDeviceSignalService deviceSignalService;
    private final ICreditConsentService consentService;
    private final ICreditBehaviorEventService behaviorEventService;
    private final CreditBehaviorProperties behaviorProperties;

    @Override
    public RemoteCreditDeviceReportResult reportDevice(RemoteCreditDeviceReportBo request) {
        if (request == null) {
            throw new ServiceException("设备上报请求不能为空");
        }
        requireText(request.getMallOrderNo(), "商城订单编号");
        requireText(request.getCreditApplyNo(), "授信申请编号");
        if (request.getCustomerUserId() == null) {
            throw new ServiceException("商城客户账户ID不能为空");
        }
        if (request.getDevice() == null) {
            throw new ServiceException("设备信号不能为空");
        }
        CreditApply apply = requireOwnedApply(request.getCreditApplyNo(), request.getMallOrderNo(),
            request.getCustomerUserId());
        CreditCustomerDevice saved = deviceSignalService.receive(apply.getApplyId(), apply.getCustomerId(),
            null, request.getDevice());
        RemoteCreditDeviceReportResult result = new RemoteCreditDeviceReportResult();
        result.setAccepted(true);
        result.setApplyNo(apply.getApplyNo());
        result.setMissingReason(saved == null ? null : saved.getMissingReason());
        return result;
    }

    @Override
    public RemoteCreditBehaviorReceiptVo reportBehaviorEvents(RemoteCreditBehaviorReportBo request) {
        if (request == null) {
            throw new ServiceException("行为事件上报请求不能为空");
        }
        requireText(request.getMallOrderNo(), "商城订单编号");
        requireText(request.getCreditApplyNo(), "授信申请编号");
        if (request.getCustomerUserId() == null) {
            throw new ServiceException("商城客户账户ID不能为空");
        }
        requireText(request.getBatchNo(), "批次号");
        if (request.getEvents() == null || request.getEvents().isEmpty()) {
            throw new ServiceException("行为事件批次不能为空");
        }
        if (!behaviorProperties.isEventEnabled()) {
            throw new ServiceException("行为事件采集未开启");
        }
        CreditApply apply = requireOwnedApply(request.getCreditApplyNo(), request.getMallOrderNo(),
            request.getCustomerUserId());
        String consentType = StringUtils.blankToDefault(behaviorProperties.consentTypeFor(EVENT_CONSENT_KEY),
            EVENT_CONSENT_KEY);
        CreditCustomerConsent consent = consentService.requireActiveValidConsent(apply.getApplyId(), consentType);
        CreditBehaviorEventReceiptVo receipt = behaviorEventService.ingest(apply.getApplyNo(),
            toBatch(request, consent.getId()));
        return toRemoteReceipt(receipt);
    }

    private CreditApply requireOwnedApply(String applyNo, String mallOrderNo, Long customerUserId) {
        CreditApply versioned = applyMapper.selectOne(Wrappers.<CreditApply>lambdaQuery()
            .eq(CreditApply::getMallOrderNo, mallOrderNo)
            .eq(CreditApply::getMallUserId, customerUserId));
        if (versioned != null) {
            if (!Objects.equals(versioned.getApplyNo(), applyNo)) {
                throw new ServiceException("授信申请或商城客户归属不匹配");
            }
            return versioned;
        }
        CreditApply legacy = applyMapper.selectOne(Wrappers.<CreditApply>lambdaQuery()
            .eq(CreditApply::getMallOrderNo, mallOrderNo)
            .eq(CreditApply::getCustomerId, customerUserId)
            .isNull(CreditApply::getMallUserId));
        if (legacy == null || !Objects.equals(legacy.getApplyNo(), applyNo)) {
            throw new ServiceException("授信申请或商城客户归属不匹配");
        }
        return legacy;
    }

    private CreditBehaviorEventBatchBo toBatch(RemoteCreditBehaviorReportBo request, Long consentId) {
        CreditBehaviorEventBatchBo batch = new CreditBehaviorEventBatchBo();
        batch.setBatchNo(request.getBatchNo().trim());
        batch.setConsentId(consentId);
        batch.setSessionId(StringUtils.blankToDefault(request.getSessionId(), ""));
        batch.setSourcePlatform(StringUtils.blankToDefault(request.getSourcePlatform(), "H5"));
        batch.setSdkVersion(request.getSdkVersion());
        batch.setDeviceId(request.getDeviceId());
        batch.setIp(request.getIp());
        List<CreditBehaviorEventItemBo> items = new ArrayList<>();
        for (RemoteCreditBehaviorEventItemBo item : request.getEvents()) {
            items.add(toItem(item));
        }
        batch.setEvents(items);
        return batch;
    }

    private CreditBehaviorEventItemBo toItem(RemoteCreditBehaviorEventItemBo source) {
        if (source == null) {
            throw new ServiceException("行为事件不能为空");
        }
        CreditBehaviorEventItemBo target = new CreditBehaviorEventItemBo();
        target.setEventNo(source.getEventNo());
        target.setEventType(source.getEventType());
        target.setPageCode(source.getPageCode());
        target.setFieldCode(source.getFieldCode());
        target.setEventTime(source.getEventTime());
        target.setClientTime(source.getClientTime());
        target.setAttributes(source.getAttributes() == null ? null : source.getAttributes());
        return target;
    }

    private RemoteCreditBehaviorReceiptVo toRemoteReceipt(CreditBehaviorEventReceiptVo receipt) {
        RemoteCreditBehaviorReceiptVo result = new RemoteCreditBehaviorReceiptVo();
        if (receipt == null) {
            return result;
        }
        result.setBatchNo(receipt.getBatchNo());
        result.setAccepted(receipt.isAccepted());
        result.setReceivedCount(receipt.getReceivedCount());
        result.setInsertedCount(receipt.getInsertedCount());
        result.setDuplicateCount(receipt.getDuplicateCount());
        result.setReceivedTime(receipt.getReceivedTime());
        return result;
    }

    private void requireText(String value, String label) {
        if (StringUtils.isBlank(value)) {
            throw new ServiceException(label + "不能为空");
        }
    }
}
