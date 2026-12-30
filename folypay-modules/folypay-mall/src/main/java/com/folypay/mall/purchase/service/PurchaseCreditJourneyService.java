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
import com.folypay.credit.api.domain.RemoteCreditOfferSelectBo;
import com.folypay.credit.api.domain.RemoteCreditDraftCreateBo;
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
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditConfirmBo;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditRenewBo;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditSignBo;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditSelectBo;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.mall.store.service.StoreEvidenceService;
import com.folypay.mall.store.service.StoreWorkbenchModels;
import com.folypay.mall.store.service.StoreWorkbenchProperties;
import com.folypay.mall.service.impl.InstallmentProfileValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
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
    private final IMallOrderService mallOrderService;
    private final InstallmentProfileValidator profileValidator;
    private final PurchaseOutboxDispatcher outboxDispatcher;
    private final StoreEvidenceService storeEvidenceService;

    @Autowired(required = false)
    private StoreWorkbenchProperties storeProperties;

    /** 查询本人流程分期订单的版本化授信状态，草稿尚未建立时按订单恢复一次并回填补齐申请编号。 */
    public RemoteCreditGrantStateVo state(String orderNo) {
        MallOrder order = requireOwnedOrder(orderNo);
        RemoteCreditGrantStateVo state = mallCreditService.getCreditGrantState(order.getOrderNo(), order.getUserId());
        if (state == null && StringUtils.isBlank(order.getCreditApplyNo())) {
            if (isStoreAssisted(order)) {
                state = pendingDraftState(order);
                state.setOrderStatus(order.getStatus());
                enrichStoreAssistedState(order, state);
                return state;
            }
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
        if (state != null && mallOrderService != null) {
            // 旧订单可能已在信贷侧签署生效但商城状态仍停在待授信，读取时按服务端事实补齐。
            mallOrderService.syncVersionedCreditApproval(order, state);
        }
        if (state != null) {
            state.setOrderStatus(order.getStatus());
        }
        enrichStoreAssistedState(order, state);
        return state;
    }

    /** 代客订单尚无授信草稿时返回可区分的待填写状态，不要求前台等待或刷新。 */
    private RemoteCreditGrantStateVo pendingDraftState(MallOrder order) {
        RemoteCreditGrantStateVo state = new RemoteCreditGrantStateVo();
        state.setCustomerUserId(order.getUserId());
        state.setMallOrderNo(order.getOrderNo());
        state.setProfileSaved(Boolean.FALSE);
        state.setNextStep("FILL_DRAFT");
        state.setGoodsPrice(order.getTotalAmount());
        state.setCanSelectPlan(Boolean.FALSE);
        state.setCanConfirm(Boolean.FALSE);
        state.setCanRenew(Boolean.FALSE);
        return state;
    }

    private void enrichStoreAssistedState(MallOrder order, RemoteCreditGrantStateVo state) {
        if (state == null || !isStoreAssisted(order)) {
            return;
        }
        MallGoods goods = firstGoods(order);
        if (goods != null && goods.getMinDownPayment() != null) {
            state.setMinDownPayment(goods.getMinDownPayment());
        }
        if (state.getGoodsPrice() == null) {
            state.setGoodsPrice(order.getTotalAmount());
        }
        boolean planSelected = order.getInstallmentTerm() != null && order.getInstallmentTerm() > 0
            && order.getInstallmentAmount() != null && order.getInstallmentAmount().signum() > 0;
        state.setPlanSelectionRequired(!planSelected);
        if (!planSelected) {
            state.setCanConfirm(Boolean.FALSE);
        }
    }

    /** 客户在风控通过后选择首付与期数，成功后按服务端结果回写订单金额与期数。 */
    public RemoteCreditActionVo selectOffer(String orderNo, PurchaseCreditSelectBo bo) {
        if (bo == null || StringUtils.isBlank(bo.getRequestId()) || bo.getDownPayment() == null
            || bo.getDownPayment().signum() <= 0 || bo.getTerm() == null || bo.getTerm() <= 0) {
            throw new ServiceException(bo != null && bo.getDownPayment() != null
                && bo.getDownPayment().signum() <= 0 ? "首付金额必须大于0"
                : "方案选择请求要素不完整");
        }
        MallOrder order = requireOwnedCreditOrder(orderNo);
        if (!isStoreAssisted(order)) {
            throw new ServiceException("仅门店代客分期订单支持选择首付与期数");
        }
        RemoteCreditOfferSelectBo request = new RemoteCreditOfferSelectBo();
        request.setRequestId(bo.getRequestId());
        request.setActorType("CUSTOMER");
        request.setCustomerUserId(order.getUserId());
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(order.getCreditApplyNo());
        request.setDownPayment(bo.getDownPayment());
        request.setTerm(bo.getTerm());
        RemoteCreditActionVo result = mallCreditService.selectCreditOffer(request);
        BigDecimal installmentAmount = result != null && result.getAdjustedAmount() != null
            ? result.getAdjustedAmount() : order.getTotalAmount().subtract(bo.getDownPayment());
        orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
            .set(MallOrder::getDownPayment, bo.getDownPayment())
            .set(MallOrder::getInstallmentAmount, installmentAmount)
            .set(MallOrder::getInstallmentTerm, bo.getTerm())
            .eq(MallOrder::getOrderId, order.getOrderId()));
        return result;
    }

    /**
     * 保存完整可编辑草稿版本，不触发最终风控。
     */
    public RemoteCreditVersionVo saveDraft(String orderNo, AppInstallmentSubmitBo bo) {
        MallOrder order = requireOwnedOrder(orderNo);
        RemoteApplyMessage application = prepare(order, bo, false);
        if (isStoreAssisted(order) && StringUtils.isBlank(order.getCreditApplyNo())) {
            // 首次有效资料保存时以订单号为稳定标识创建草稿，超时/已存在时按原订单恢复，避免重复申请。
            profileValidator.validate(application);
            RemoteCreditDraftCreateBo create = new RemoteCreditDraftCreateBo();
            create.setRequestId(order.getOrderNo());
            create.setCustomerUserId(order.getUserId());
            create.setMallOrderNo(order.getOrderNo());
            create.setApplication(application);
            try {
                RemoteCreditVersionVo created = mallCreditService.createCreditDraft(create);
                if (created != null && StringUtils.isNotBlank(created.getApplyNo())) {
                    backfillCreditApplyNo(order, created.getApplyNo());
                }
                updateAssistedContactName(order, application);
                return created;
            } catch (RuntimeException exception) {
                RemoteCreditGrantStateVo recovered = mallCreditService.getCreditGrantState(order.getOrderNo(),
                    order.getUserId());
                if (recovered == null || StringUtils.isBlank(recovered.getApplyNo())) {
                    throw exception;
                }
                backfillCreditApplyNo(order, recovered.getApplyNo());
                RemoteCreditVersionVo original = mallCreditService.getCreditVersionByRequest(order.getOrderNo(),
                    order.getUserId(), order.getOrderNo());
                if (original != null) {
                    updateAssistedContactName(order, application);
                    return original;
                }
                order = orderMapper.selectById(order.getOrderId());
            }
        }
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
        RemoteCreditVersionVo saved = mallCreditService.saveCreditDraft(request);
        updateAssistedContactName(order, application);
        return saved;
    }

    /** 查询本人订单最新的可编辑草稿，申请尚未建立时按原命令恢复一次。 */
    public RemoteCreditDraftVo getDraft(String orderNo) {
        MallOrder order = requireOwnedOrder(orderNo);
        if (isStoreAssisted(order) && StringUtils.isBlank(order.getCreditApplyNo())) {
            return null;
        }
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
        if (isStoreAssisted(order) && (order.getInstallmentTerm() == null || order.getInstallmentTerm() <= 0
            || order.getInstallmentAmount() == null || order.getInstallmentAmount().signum() <= 0)) {
            throw new ServiceException("请先选择首付与期数方案，再确认授信方案");
        }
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
        request.setContractReadConfirmed(bo.getContractReadConfirmed());
        request.setContractContentSha256(bo.getContractContentSha256());
        RemoteCreditActionVo result = mallCreditService.signCreditOfferContract(request);
        RemoteCreditGrantStateVo state = mallCreditService.getCreditGrantState(order.getOrderNo(), order.getUserId());
        if (state != null && mallOrderService != null) {
            mallOrderService.syncVersionedCreditApproval(order, state);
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
        apply.setCurrency(order.getCurrency());
        apply.setPurpose(StringUtils.blankToDefault(apply.getPurpose(), "分期购买"));
        apply.setMallOrderNo(order.getOrderNo());
        if (isStoreAssisted(order) && needsTemporaryPlan(order)) {
            BigDecimal goodsPrice = order.getTotalAmount();
            BigDecimal minDown = temporaryDownPayment(order, goodsPrice);
            apply.setGoodsPrice(goodsPrice);
            apply.setDownPayment(minDown);
            apply.setApplyAmount(goodsPrice.subtract(minDown));
            apply.setApplyTerm(defaultAssistedTerm());
        } else {
            apply.setApplyAmount(order.getInstallmentAmount());
            apply.setApplyTerm(order.getInstallmentTerm());
            apply.setDownPayment(order.getDownPayment());
            apply.setGoodsPrice(order.getTotalAmount());
        }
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

    public StoreWorkbenchModels.VehicleEvidenceResponse vehicleEvidence(String orderNo) {
        MallOrder order = requireOwnedVehicleEvidenceOrder(orderNo);
        return storeEvidenceService.getCustomerVehicleEvidence(order);
    }

    public StoreWorkbenchModels.VehicleEvidenceResponse saveVehicleEvidence(
        String orderNo, StoreWorkbenchModels.VehicleEvidenceRequest request) {
        MallOrder order = requireOwnedVehicleEvidenceOrder(orderNo);
        return storeEvidenceService.saveCustomerVehicleEvidence(order, request);
    }

    private MallOrder requireOwnedOrder(String orderNo) {
        Long customerId = currentUserId();
        MallOrder order = StringUtils.isBlank(orderNo) ? null
            : orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null || !customerId.equals(order.getUserId())
            || !PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())
            || (order.getPurchaseProcessId() == null && !isStoreAssisted(order))) {
            throw new ServiceException("订单不存在或无权访问");
        }
        return order;
    }

    /** 车辆照片同时服务分期与全款订单，客户本人可读写未取消订单的证据草稿。 */
    private MallOrder requireOwnedVehicleEvidenceOrder(String orderNo) {
        Long customerId = currentUserId();
        MallOrder order = StringUtils.isBlank(orderNo) ? null
            : orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null || !customerId.equals(order.getUserId())) {
            throw new ServiceException("订单不存在或无权访问");
        }
        boolean full = PayTypeEnum.FULL.getCode().equals(order.getPayType())
            && !OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus());
        boolean installment = PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())
            && (order.getPurchaseProcessId() != null || isStoreAssisted(order));
        if (!full && !installment) {
            throw new ServiceException("订单不存在或无权访问");
        }
        return order;
    }

    private boolean isStoreAssisted(MallOrder order) {
        return order != null && "STORE_ASSISTED".equals(order.getSource());
    }

    private boolean needsTemporaryPlan(MallOrder order) {
        return order.getDownPayment() == null || order.getDownPayment().signum() <= 0
            || order.getInstallmentTerm() == null || order.getInstallmentTerm() <= 0
            || order.getInstallmentAmount() == null || order.getInstallmentAmount().signum() <= 0;
    }

    private BigDecimal temporaryDownPayment(MallOrder order, BigDecimal goodsPrice) {
        MallGoods goods = firstGoods(order);
        BigDecimal minDown = goods == null || goods.getMinDownPayment() == null
            ? BigDecimal.ZERO : goods.getMinDownPayment();
        if (minDown.signum() < 0 || minDown.compareTo(goodsPrice) >= 0) {
            return BigDecimal.ZERO;
        }
        return minDown.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private int defaultAssistedTerm() {
        int configured = storeProperties == null ? 12 : storeProperties.getAssistedDefaultTerm();
        return configured > 0 ? configured : 12;
    }

    private MallGoods firstGoods(MallOrder order) {
        MallOrderItem item = itemMapper.lambda().eq(MallOrderItem::getOrderId, order.getOrderId())
            .orderByAsc(MallOrderItem::getOrderItemId).last("limit 1").one();
        return item == null || item.getGoodsId() == null ? null : goodsMapper.selectById(item.getGoodsId());
    }

    private void updateAssistedContactName(MallOrder order, RemoteApplyMessage application) {
        if (!isStoreAssisted(order) || application == null || application.getCustomerInfo() == null) {
            return;
        }
        String name = application.getCustomerInfo().getCustomerName();
        if (StringUtils.isBlank(name) || StringUtils.isNotBlank(order.getContactName())) {
            return;
        }
        orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
            .set(MallOrder::getContactName, name.trim())
            .eq(MallOrder::getOrderId, order.getOrderId()));
        order.setContactName(name.trim());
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
