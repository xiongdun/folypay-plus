package com.folypay.mall.purchase.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReceiptVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportResult;
import com.folypay.credit.api.domain.RemoteCreditDraftSaveBo;
import com.folypay.credit.api.domain.RemoteCreditDraftVo;
import com.folypay.credit.api.domain.RemoteCreditFormalSubmitBo;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.credit.api.domain.RemoteCreditOfferConfirmBo;
import com.folypay.credit.api.domain.RemoteCreditOfferRenewBo;
import com.folypay.credit.api.domain.RemoteCreditOfferSignBo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.mall.config.properties.MallPurchaseProperties;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.bo.AppCreditBehaviorReportBo;
import com.folypay.mall.domain.bo.AppCreditDeviceReportBo;
import com.folypay.mall.domain.bo.AppInstallmentSubmitBo;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditConfirmBo;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditRenewBo;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditSignBo;
import com.folypay.mall.service.impl.InstallmentProfileValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 新成交流程的客户 H5 授信命令入口。只允许客户本人用自己的会话推进。
 */
@Service
@RequiredArgsConstructor
public class PurchaseCreditJourneyService {

    private final MallPurchaseProperties purchaseProperties;
    private final MallOrderMapper orderMapper;
    private final MallOrderItemMapper itemMapper;
    private final MallGoodsMapper goodsMapper;
    private final MallCreditService mallCreditService;
    private final InstallmentProfileValidator profileValidator;
    private final PurchaseOutboxDispatcher outboxDispatcher;

    /** 查询本人流程分期订单的版本化授信状态，草稿尚未建立时按订单恢复一次并回填补齐申请编号。 */
    public RemoteCreditGrantStateVo state(String orderNo) {
        MallOrder order = requireOwnedOrder(orderNo);
        RemoteCreditGrantStateVo state = mallCreditService.getCreditGrantState(order.getOrderNo(), order.getUserId());
        if (state == null && StringUtils.isBlank(order.getCreditApplyNo())) {
            outboxDispatcher.recoverCreditDraft(order.getOrderId());
            order = orderMapper.selectById(order.getOrderId());
            if (order == null) {
                return null;
            }
            state = mallCreditService.getCreditGrantState(order.getOrderNo(), order.getUserId());
        }
        if (state != null && StringUtils.isBlank(order.getCreditApplyNo())
            && StringUtils.isNotBlank(state.getApplyNo())) {
            backfillCreditApplyNo(order, state.getApplyNo());
        }
        return state;
    }

    /**
     * 保存完整可编辑草稿版本，不触发最终风控。
     */
    public RemoteCreditVersionVo saveDraft(String orderNo, AppInstallmentSubmitBo bo) {
        MallOrder order = requireOwnedOrder(orderNo);
        RemoteApplyMessage application = prepare(order, bo, false);
        // 正常流程页面进入时已通过 state() 回填 creditApplyNo；只有缺失时才查一次授信状态。
        // saveCreditDraft 本身会在 credit 侧按请求号幂等并递增版本，不应在每次保存草稿前再串行 RPC 查状态。
        RemoteCreditGrantStateVo state = null;
        if (StringUtils.isBlank(order.getCreditApplyNo())) {
            state = requireCreditState(order);
        }
        RemoteCreditDraftSaveBo request = new RemoteCreditDraftSaveBo();
        request.setRequestId(bo.getRequestId());
        request.setCustomerUserId(order.getUserId());
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(order.getCreditApplyNo());
        if (state != null) {
            request.setVersion(state.getLatestVersion());
        }
        request.setApplication(application);
        return mallCreditService.saveCreditDraft(request);
    }

    /** 查询本人订单最新的可编辑草稿，申请尚未建立时按原命令恢复一次。 */
    public RemoteCreditDraftVo getDraft(String orderNo) {
        MallOrder order = requireOwnedOrder(orderNo);
        if (StringUtils.isBlank(order.getCreditApplyNo())) {
            requireCreditState(order);
        }
        if (StringUtils.isBlank(order.getCreditApplyNo())) {
            throw new ServiceException("授信草稿尚未建立，请稍后重试");
        }
        return mallCreditService.getLatestCreditDraft(order.getOrderNo(), order.getUserId(), order.getCreditApplyNo());
    }

    /**
     * 保存最新正式资料并冻结为该请求对应版本，之后只对该版本启动最终风控。
     */
    public RemoteCreditVersionVo submit(String orderNo, AppInstallmentSubmitBo bo) {
        MallOrder order = requireOwnedOrder(orderNo);
        RemoteCreditVersionVo recovered = mallCreditService.getCreditVersionByRequest(bo.getRequestId(),
            order.getUserId(), order.getOrderNo());
        if (recovered != null) {
            return recovered;
        }
        RemoteApplyMessage application = prepare(order, bo, true);
        RemoteCreditGrantStateVo state = requireCreditState(order);
        if (!"DRAFT".equals(state.getLatestVersionStatus())) {
            throw new ServiceException("当前授信版本不是可正式提交的草稿");
        }
        if (!"SUBMIT".equals(state.getNextStep())) {
            throw new ServiceException("请先完成身份验证，再正式提交授信申请");
        }
        RemoteCreditDraftSaveBo save = new RemoteCreditDraftSaveBo();
        save.setRequestId("S:" + DigestUtil.sha256Hex(bo.getRequestId()).substring(0, 40));
        save.setCustomerUserId(order.getUserId());
        save.setMallOrderNo(order.getOrderNo());
        save.setCreditApplyNo(order.getCreditApplyNo());
        save.setVersion(state.getLatestVersion());
        save.setApplication(application);
        RemoteCreditVersionVo saved = mallCreditService.saveCreditDraft(save);
        if (saved == null || saved.getVersion() == null) {
            throw new ServiceException("授信草稿保存结果不完整");
        }
        RemoteCreditFormalSubmitBo submit = new RemoteCreditFormalSubmitBo();
        submit.setRequestId(bo.getRequestId());
        submit.setCustomerUserId(order.getUserId());
        submit.setMallOrderNo(order.getOrderNo());
        submit.setCreditApplyNo(order.getCreditApplyNo());
        submit.setVersion(saved.getVersion());
        submit.setApplication(application);
        return mallCreditService.submitCreditVersion(submit);
    }

    /** 校验本人订单归属并转发浏览器可真实采集的设备基础信号。 */
    public RemoteCreditDeviceReportResult reportDevice(String orderNo, AppCreditDeviceReportBo bo) {
        if (bo == null || bo.getDevice() == null) {
            throw new ServiceException("设备信号不能为空");
        }
        MallOrder order = requireOwnedCreditOrder(orderNo);
        RemoteCreditDeviceReportBo request = new RemoteCreditDeviceReportBo();
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(order.getCreditApplyNo());
        request.setCustomerUserId(order.getUserId());
        request.setDevice(bo.getDevice());
        return mallCreditService.reportCreditDevice(request);
    }

    /** 校验本人订单归属并转发行为事件批次，授权由信贷侧从申请解析。 */
    public RemoteCreditBehaviorReceiptVo reportBehaviorEvents(String orderNo, AppCreditBehaviorReportBo bo) {
        if (bo == null || bo.getEvents() == null || bo.getEvents().isEmpty()) {
            throw new ServiceException("行为事件批次不能为空");
        }
        MallOrder order = requireOwnedCreditOrder(orderNo);
        RemoteCreditBehaviorReportBo request = new RemoteCreditBehaviorReportBo();
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(order.getCreditApplyNo());
        request.setCustomerUserId(order.getUserId());
        request.setBatchNo(bo.getBatchNo());
        request.setSessionId(bo.getSessionId());
        request.setSourcePlatform(bo.getSourcePlatform());
        request.setSdkVersion(bo.getSdkVersion());
        request.setDeviceId(bo.getDeviceId());
        request.setIp(bo.getIp());
        request.setEvents(bo.getEvents());
        return mallCreditService.reportCreditBehaviorEvents(request);
    }

    /** 客户本人确认当前有效核准方案版本。 */
    public RemoteCreditActionVo confirmOffer(String orderNo, PurchaseCreditConfirmBo bo) {
        MallOrder order = requireOwnedCreditOrder(orderNo);
        RemoteCreditOfferConfirmBo request = new RemoteCreditOfferConfirmBo();
        request.setRequestId(bo.getRequestId());
        request.setActorType("CUSTOMER");
        request.setCustomerUserId(order.getUserId());
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(order.getCreditApplyNo());
        request.setOfferId(bo.getOfferId());
        request.setOfferVersion(bo.getOfferVersion());
        return mallCreditService.confirmCreditOffer(request);
    }

    /** 客户本人幂等重出当前过期且可重出的授信方案，不创建新订单或付款。 */
    public RemoteCreditActionVo renewOffer(String orderNo, PurchaseCreditRenewBo bo) {
        MallOrder order = requireOwnedCreditOrder(orderNo);
        RemoteCreditOfferRenewBo request = new RemoteCreditOfferRenewBo();
        request.setRequestId(bo.getRequestId());
        request.setActorType("CUSTOMER");
        request.setCustomerUserId(order.getUserId());
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(order.getCreditApplyNo());
        request.setOfferId(bo.getOfferId());
        request.setOfferVersion(bo.getOfferVersion());
        return mallCreditService.renewCreditOffer(request);
    }

    /** 客户本人签署当前方案对应合同，成功后同步真实合同引用。 */
    public RemoteCreditActionVo signOffer(String orderNo, PurchaseCreditSignBo bo) {
        MallOrder order = requireOwnedCreditOrder(orderNo);
        RemoteCreditOfferSignBo request = new RemoteCreditOfferSignBo();
        request.setRequestId(bo.getRequestId());
        request.setActorType("CUSTOMER");
        request.setCustomerUserId(order.getUserId());
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(order.getCreditApplyNo());
        request.setOfferId(bo.getOfferId());
        request.setOfferVersion(bo.getOfferVersion());
        request.setContractId(bo.getContractId());
        request.setContractVersion(bo.getContractVersion());
        request.setEvidenceResourceRef(bo.getEvidenceResourceRef());
        request.setEvidenceSha256(bo.getEvidenceSha256());
        RemoteCreditActionVo result = mallCreditService.signCreditOfferContract(request);
        RemoteCreditGrantStateVo state = mallCreditService.getCreditGrantState(order.getOrderNo(), order.getUserId());
        if (state != null && Boolean.TRUE.equals(state.getContractEffective())
            && StringUtils.isNotBlank(state.getContractNo())) {
            orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
                .set(MallOrder::getCreditContractNo, state.getContractNo())
                .set(com.folypay.mall.domain.MallOrder::getCreditApplyNo, state.getApplyNo())
                .eq(MallOrder::getOrderId, order.getOrderId()));
        }
        return result;
    }

    private RemoteApplyMessage prepare(MallOrder order, AppInstallmentSubmitBo bo, boolean validateProfile) {
        if (bo == null || StringUtils.isBlank(bo.getRequestId()) || bo.getApplication() == null
            || bo.getApplication().getHeader() == null || bo.getApplication().getApplyInfo() == null) {
            throw new ServiceException("正式资料请求不完整");
        }
        RemoteApplyMessage message = bo.getApplication();
        if (validateProfile) {
            profileValidator.validate(message);
        }
        ApplyHeader header = message.getHeader();
        header.setSeqNo(bo.getRequestId());
        header.setPartnerReqNo(order.getOrderNo());
        header.setChannel("MALL_H5");
        header.setTimestamp(MallTime.now());
        header.setSign(null);
        ApplyInfo apply = message.getApplyInfo();
        apply.setApplyAmount(order.getInstallmentAmount());
        apply.setCurrency(order.getCurrency());
        apply.setApplyTerm(order.getInstallmentTerm());
        apply.setPurpose(StringUtils.blankToDefault(apply.getPurpose(), "分期购买"));
        apply.setDownPayment(order.getDownPayment());
        apply.setGoodsPrice(order.getTotalAmount());
        apply.setMallOrderNo(order.getOrderNo());
        MallOrderItem item = itemMapper.lambda().eq(MallOrderItem::getOrderId, order.getOrderId())
            .orderByAsc(MallOrderItem::getOrderItemId).last("limit 1").one();
        if (item != null) {
            apply.setGoodsId(item.getGoodsId());
            MallGoods goods = goodsMapper.selectById(item.getGoodsId());
            apply.setGoodsName(StringUtils.isNotBlank(item.getGoodsNameEs()) ? item.getGoodsNameEs()
                : goods == null ? null : goods.getNameEs());
        }
        return message;
    }

    private MallOrder requireOwnedOrder(String orderNo) {
        Long customerId = currentUserId();
        MallOrder order = StringUtils.isBlank(orderNo) ? null
            : orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null || !customerId.equals(order.getUserId()) || order.getPurchaseProcessId() == null
            || !PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())) {
            throw new ServiceException("订单不存在或无权访问");
        }
        return order;
    }

    private MallOrder requireOwnedCreditOrder(String orderNo) {
        MallOrder order = requireOwnedOrder(orderNo);
        if (StringUtils.isBlank(order.getCreditApplyNo())) {
            RemoteCreditGrantStateVo state = mallCreditService.getCreditGrantState(order.getOrderNo(),
                order.getUserId());
            if (state == null || StringUtils.isBlank(state.getApplyNo())) {
                throw new ServiceException("授信草稿尚未建立，请稍后重试");
            }
            backfillCreditApplyNo(order, state.getApplyNo());
        }
        return order;
    }

    private RemoteCreditGrantStateVo requireCreditState(MallOrder order) {
        RemoteCreditGrantStateVo state = mallCreditService.getCreditGrantState(order.getOrderNo(), order.getUserId());
        if (state == null || state.getLatestVersion() == null) {
            throw new ServiceException("授信草稿尚未建立，请稍后重试");
        }
        if (StringUtils.isBlank(order.getCreditApplyNo()) && StringUtils.isNotBlank(state.getApplyNo())) {
            backfillCreditApplyNo(order, state.getApplyNo());
        }
        if (StringUtils.isBlank(order.getCreditApplyNo())) {
            throw new ServiceException("授信草稿尚未建立，请稍后重试");
        }
        return state;
    }

    private void backfillCreditApplyNo(MallOrder order, String applyNo) {
        orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
            .set(MallOrder::getCreditApplyNo, applyNo)
            .eq(MallOrder::getOrderId, order.getOrderId())
            .and(wrapper -> wrapper.isNull(MallOrder::getCreditApplyNo)
                .or().eq(MallOrder::getCreditApplyNo, "")));
        order.setCreditApplyNo(applyNo);
    }

    Long currentUserId() {
        return LoginHelper.getUserId();
    }
}
