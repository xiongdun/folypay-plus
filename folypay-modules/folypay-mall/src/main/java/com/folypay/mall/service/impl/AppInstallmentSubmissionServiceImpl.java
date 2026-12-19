package com.folypay.mall.service.impl;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.credit.api.domain.RemoteInstallmentIntakeBo;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallInstallmentSubmission;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.bo.AppInstallmentSubmitBo;
import com.folypay.mall.domain.vo.AppInstallmentSubmissionVo;
import com.folypay.mall.enums.InstallmentSubmissionStatusEnum;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallInstallmentSubmissionMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.service.IAppInstallmentSubmissionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * 客户正式资料提交实现;远程调用不参与本地事务,未知结果按原requestId恢复。
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppInstallmentSubmissionServiceImpl implements IAppInstallmentSubmissionService {

    private final AppInstallmentOrderAccess orderAccess;
    private final MallInstallmentSubmissionMapper submissionMapper;
    private final MallOrderItemMapper orderItemMapper;
    private final MallGoodsMapper goodsMapper;
    private final MallCreditService mallCreditService;
    private final MallInstallmentProperties installmentProperties;
    private final InstallmentProfileValidator profileValidator;
    private final JsonMapper jsonMapper;

    @Override
    public AppInstallmentSubmissionVo submit(String orderNo, AppInstallmentSubmitBo bo) {
        Long customerId = currentUserId();
        if (bo == null || StringUtils.isBlank(bo.getRequestId())) {
            throw new ServiceException("requestId: 请求流水号不能为空");
        }
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        String creditApplyNo = requireCreditApplyNo(order);
        MallInstallmentSubmission existing = findSubmission(order, bo.getRequestId());
        if (existing == null && !installmentProperties.getJourney().isEnabled()) {
            throw new ServiceException("分期新旅程暂未开放");
        }
        boolean duplicated = existing != null;
        RemoteApplyMessage payload = preparePayload(order, bo, existing);
        String payloadJson = jsonMapper.writeValueAsString(payload);
        String payloadHash = DigestUtil.sha256Hex(payloadJson);
        if (existing == null) {
            requireSubmittableOrder(order);
            MallInstallmentSubmission created = newSubmission(order, customerId, bo.getRequestId(),
                creditApplyNo, payloadJson, payloadHash);
            try {
                submissionMapper.insert(created);
                existing = created;
            } catch (DuplicateKeyException exception) {
                existing = findSubmission(order, bo.getRequestId());
                if (existing == null) {
                    throw exception;
                }
                duplicated = true;
                // 并发首次插入时以先登记报文的服务端时间和产品事实重新计算哈希。
                payload = preparePayload(order, bo, existing);
                payloadJson = jsonMapper.writeValueAsString(payload);
                payloadHash = DigestUtil.sha256Hex(payloadJson);
            }
        }
        validateSameRequest(existing, order, creditApplyNo, payloadHash);

        if (isTerminal(existing.getStatus())) {
            return toVo(existing, true);
        }
        if (InstallmentSubmissionStatusEnum.UNKNOWN.name().equals(existing.getStatus())
            || InstallmentSubmissionStatusEnum.PROCESSING.name().equals(existing.getStatus())) {
            try {
                RemoteApplyResult recovered = mallCreditService.getInstallmentIntake(
                    order.getOrderNo(), creditApplyNo, customerId, bo.getRequestId());
                if (recovered != null) {
                    return acceptResult(existing, order, customerId, bo.getRequestId(), recovered, true);
                }
            } catch (RuntimeException exception) {
                log.warn("正式提交查单失败,保留UNKNOWN,orderNo={},requestId={},reason={}",
                    order.getOrderNo(), bo.getRequestId(), exception.getClass().getSimpleName());
                markUnknown(existing, "credit查单暂不可用,请按原请求号重试");
                return toVo(existing, true);
            }
        }

        RemoteInstallmentIntakeBo request = new RemoteInstallmentIntakeBo();
        request.setRequestId(bo.getRequestId());
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(creditApplyNo);
        request.setCustomerId(customerId);
        request.setPayload(payload);
        try {
            RemoteApplyResult result = mallCreditService.submitInstallmentIntake(request);
            return acceptResult(existing, order, customerId, bo.getRequestId(), result, duplicated);
        } catch (ServiceException exception) {
            existing.setStatus(InstallmentSubmissionStatusEnum.REJECTED.name());
            existing.setResultMessage(abbreviate(exception.getMessage()));
            existing.setUpdateTime(MallTime.now());
            submissionMapper.updateById(existing);
            throw exception;
        } catch (RuntimeException exception) {
            log.warn("正式提交响应未知,orderNo={},requestId={},reason={}",
                order.getOrderNo(), bo.getRequestId(), exception.getClass().getSimpleName());
            markUnknown(existing, "credit响应结果未知,请使用原请求号重试");
            return toVo(existing, true);
        }
    }

    private AppInstallmentSubmissionVo acceptResult(MallInstallmentSubmission submission, MallOrder order,
                                                     Long customerId, String requestId,
                                                     RemoteApplyResult result, boolean duplicated) {
        if (result == null) {
            markUnknown(submission, "credit空响应,结果未知");
            return toVo(submission, true);
        }
        if (!order.getCreditApplyNo().equals(result.getApplyNo())
            || result.getCustomerId() != null && !customerId.equals(result.getCustomerId())
            || StringUtils.isNotBlank(result.getRequestId()) && !requestId.equals(result.getRequestId())) {
            markUnknown(submission, "credit回执归属冲突,结果未知");
            return toVo(submission, true);
        }
        String remoteStatus = StringUtils.blankToDefault(result.getStatus(), "SUBMITTED");
        if (!List.of("SUBMITTED", "DUPLICATE", "ACCEPTED", "PROCESSING").contains(remoteStatus)) {
            submission.setStatus(InstallmentSubmissionStatusEnum.REJECTED.name());
            submission.setResultMessage(abbreviate(result.getMessage()));
            submission.setResultPayload(jsonMapper.writeValueAsString(result));
            submission.setUpdateTime(MallTime.now());
            submissionMapper.updateById(submission);
            return toVo(submission, true);
        }
        submission.setStatus("PROCESSING".equals(remoteStatus)
            ? InstallmentSubmissionStatusEnum.PROCESSING.name() : InstallmentSubmissionStatusEnum.ACCEPTED.name());
        submission.setCreditApplyNo(result.getApplyNo());
        submission.setResultPayload(jsonMapper.writeValueAsString(result));
        submission.setResultMessage(abbreviate(result.getMessage()));
        if (submission.getAcceptedTime() == null && !"PROCESSING".equals(remoteStatus)) {
            submission.setAcceptedTime(MallTime.now());
        }
        submission.setUpdateTime(MallTime.now());
        submissionMapper.updateById(submission);
        return toVo(submission, duplicated || Boolean.TRUE.equals(result.getDuplicated()));
    }

    private RemoteApplyMessage preparePayload(MallOrder order, AppInstallmentSubmitBo bo,
                                              MallInstallmentSubmission existing) {
        if (bo == null || StringUtils.isBlank(bo.getRequestId()) || bo.getApplication() == null
            || bo.getApplication().getHeader() == null || bo.getApplication().getApplyInfo() == null) {
            throw new ServiceException("application: 正式提交请求、报文头和申请要素不能为空");
        }
        RemoteApplyMessage payload = bo.getApplication();
        profileValidator.validate(payload);
        RemoteApplyMessage original = existing == null ? null
            : jsonMapper.readValue(existing.getRequestPayload(), RemoteApplyMessage.class);

        ApplyHeader header = payload.getHeader();
        header.setSeqNo(bo.getRequestId());
        header.setPartnerReqNo(order.getOrderNo());
        header.setChannel("MALL_H5");
        header.setTimestamp(original != null && original.getHeader() != null
            ? original.getHeader().getTimestamp() : MallTime.now());
        header.setSign(null);

        ApplyInfo apply = payload.getApplyInfo();
        apply.setProductId(original != null && original.getApplyInfo() != null
            ? original.getApplyInfo().getProductId() : requiredProductId());
        apply.setApplyAmount(order.getInstallmentAmount());
        apply.setCurrency(order.getCurrency());
        apply.setApplyTerm(order.getInstallmentTerm());
        apply.setPurpose(StringUtils.blankToDefault(apply.getPurpose(), "分期购买"));
        apply.setDownPayment(order.getDownPayment());
        apply.setGoodsPrice(order.getTotalAmount());
        apply.setMallOrderNo(order.getOrderNo());
        MallOrderItem item = firstOrderItem(order.getOrderId());
        if (item != null) {
            apply.setGoodsId(item.getGoodsId());
            MallGoods goods = goodsMapper.selectById(item.getGoodsId());
            apply.setGoodsName(StringUtils.isNotBlank(item.getGoodsNameEs()) ? item.getGoodsNameEs()
                : goods != null ? goods.getNameEs() : null);
        } else {
            apply.setGoodsId(null);
            apply.setGoodsName(null);
        }
        return payload;
    }

    private MallOrderItem firstOrderItem(Long orderId) {
        List<MallOrderItem> items = orderItemMapper.selectList(QueryBuilder.lambda(MallOrderItem.class)
            .eq(MallOrderItem::getOrderId, orderId)
            .orderByAsc(MallOrderItem::getOrderItemId)
            .build());
        return items.isEmpty() ? null : items.getFirst();
    }

    private MallInstallmentSubmission newSubmission(MallOrder order, Long customerId, String requestId,
                                                     String creditApplyNo, String payloadJson, String payloadHash) {
        MallInstallmentSubmission submission = new MallInstallmentSubmission();
        submission.setSubmissionId(IdWorker.getId());
        submission.setOrderId(order.getOrderId());
        submission.setOrderNo(order.getOrderNo());
        submission.setUserId(customerId);
        submission.setRequestId(requestId);
        submission.setCreditApplyNo(creditApplyNo);
        submission.setRequestPayload(payloadJson);
        submission.setPayloadHash(payloadHash);
        submission.setStatus(InstallmentSubmissionStatusEnum.PENDING.name());
        submission.setVersion(0);
        submission.setCreateTime(MallTime.now());
        submission.setUpdateTime(MallTime.now());
        return submission;
    }

    private MallInstallmentSubmission findSubmission(MallOrder order, String requestId) {
        return submissionMapper.selectOne(QueryBuilder.lambda(MallInstallmentSubmission.class)
            .eq(MallInstallmentSubmission::getOrderId, order.getOrderId())
            .eq(MallInstallmentSubmission::getOrderNo, order.getOrderNo())
            .eq(MallInstallmentSubmission::getUserId, order.getUserId())
            .eq(MallInstallmentSubmission::getRequestId, requestId)
            .build());
    }

    private void validateSameRequest(MallInstallmentSubmission existing, MallOrder order,
                                     String creditApplyNo, String payloadHash) {
        if (!order.getOrderNo().equals(existing.getOrderNo()) || !creditApplyNo.equals(existing.getCreditApplyNo())
            || !payloadHash.equals(existing.getPayloadHash())) {
            throw new ServiceException("requestId: 相同订单和请求号不得提交不同报文");
        }
    }

    private boolean isTerminal(String status) {
        return InstallmentSubmissionStatusEnum.ACCEPTED.name().equals(status)
            || InstallmentSubmissionStatusEnum.REJECTED.name().equals(status);
    }

    private void requireSubmittableOrder(MallOrder order) {
        if (!OrderStatusEnum.PENDING_CREDIT.getCode().equals(order.getStatus())) {
            throw new ServiceException("orderStatus: 当前订单状态不允许普通资料提交");
        }
    }

    private String requireCreditApplyNo(MallOrder order) {
        if (StringUtils.isBlank(order.getCreditApplyNo())) {
            throw new ServiceException("creditApplyNo: 订单缺少原授信申请编号");
        }
        return order.getCreditApplyNo();
    }

    private Long requiredProductId() {
        Long productId = installmentProperties.getProductId();
        if (productId == null || productId <= 0) {
            throw new ServiceException("未配置有效的分期授信产品ID: mall.installment.product-id");
        }
        return productId;
    }

    private void markUnknown(MallInstallmentSubmission submission, String message) {
        submission.setStatus(InstallmentSubmissionStatusEnum.UNKNOWN.name());
        submission.setResultMessage(message);
        submission.setUpdateTime(MallTime.now());
        submissionMapper.updateById(submission);
    }

    private AppInstallmentSubmissionVo toVo(MallInstallmentSubmission submission, boolean duplicated) {
        AppInstallmentSubmissionVo vo = new AppInstallmentSubmissionVo();
        vo.setMallOrderNo(submission.getOrderNo());
        vo.setCreditApplyNo(submission.getCreditApplyNo());
        vo.setRequestId(submission.getRequestId());
        vo.setStatus(submission.getStatus());
        vo.setDuplicated(duplicated);
        vo.setAcceptedTime(submission.getAcceptedTime());
        vo.setMessage(submission.getResultMessage());
        return vo;
    }

    private String abbreviate(String message) {
        return message == null || message.length() <= 500 ? message : message.substring(0, 500);
    }

    /** 当前登录客户ID,不接受请求报文传入的客户身份。 */
    Long currentUserId() {
        return LoginHelper.getUserId();
    }
}
