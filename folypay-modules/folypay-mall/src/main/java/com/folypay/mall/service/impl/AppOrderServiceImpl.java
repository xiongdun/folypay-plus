package com.folypay.mall.service.impl;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.bo.AppOrderCreateBo;
import com.folypay.mall.domain.vo.MallGoodsVo;
import com.folypay.mall.domain.vo.MallOrderVo;
import com.folypay.mall.domain.vo.MallStoreVo;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.enums.GoodsStatusEnum;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.service.IAppOrderService;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.mall.store.service.StorePhoneNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 对客订单Service业务层处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@RequiredArgsConstructor
@Service
public class AppOrderServiceImpl implements IAppOrderService {

    private static final String DEFAULT_CURRENCY = "MXN";
    private static final String FLAG_YES = "1";
    private static final String FLAG_NO = "0";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    /**
     * 取货码位数
     */
    static final int PICKUP_CODE_LENGTH = 6;
    /**
     * 取货码生成重试次数
     */
    static final int PICKUP_CODE_MAX_RETRY = 5;

    private final MallOrderMapper orderMapper;
    private final MallOrderItemMapper orderItemMapper;
    private final MallGoodsMapper goodsMapper;
    private final MallStoreMapper storeMapper;
    private final MallOrderServiceImpl orderService;
    private final MallCreditService mallCreditService;
    private final MallInstallmentProperties installmentProperties;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.folypay.mall.purchase.mapper.MallCollectionOrderMapper collectionOrderMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper orderDeliveryMapper;

    /**
     * 创建到店付款的订单
     *
     * @param bo 下单参数
     * @return 订单ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(AppOrderCreateBo bo) {
        return create(bo, currentUserId(), null);
    }

    /**
     * 门店员工代客下单，复用客户订单的校验、库存和授信主链并保存员工快照。
     *
     * @param bo 下单参数
     * @param employeeId 门店员工ID
     * @param requestId 门店稳定请求号
     * @return 订单ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createForStore(AppOrderCreateBo bo, Long employeeId, String requestId) {
        return create(bo, employeeId, requestId);
    }

    /**
     * 门店轻量代客下单：仅需车型与手机号，不要求客户姓名、证件、首付、期数或 VIN，
     * 不调用旧同步授信进件；客户认领后由版本化授信旅程继续办理。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createAssistedForStore(AppOrderCreateBo bo, Long employeeId, String requestId, boolean installment) {
        if (bo == null || bo.getStoreId() == null || StringUtils.isBlank(bo.getContactPhone())) {
            throw new ServiceException("代客下单要素不完整");
        }
        String payType = installment ? PayTypeEnum.INSTALLMENT.getCode() : PayTypeEnum.FULL.getCode();
        if (installment && !installmentProperties.getJourney().isEnabled()) {
            throw new ServiceException("分期新单暂未开放");
        }
        validItems(bo.getItems());
        if (bo.getItems().size() != 1 || bo.getItems().getFirst().getQuantity() != 1) {
            throw new ServiceException("代客下单仅支持单台车辆且数量为1");
        }
        StorePhoneNormalizer.PhoneIdentity phone = StorePhoneNormalizer.normalize(bo.getContactPhone());
        Long inFlight = orderMapper.selectCount(Wrappers.<MallOrder>lambdaQuery()
            .eq(MallOrder::getSource, "STORE_ASSISTED")
            .eq(MallOrder::getContactPhoneHash, phone.hash())
            .notIn(MallOrder::getStatus, java.util.List.of(OrderStatusEnum.COMPLETED.getCode(),
                OrderStatusEnum.CANCELLED.getCode(), OrderStatusEnum.CREDIT_REJECTED.getCode(),
                OrderStatusEnum.LOAN_REJECTED.getCode())));
        if (inFlight != null && inFlight > 0) {
            throw new ServiceException("该手机号已有在途代客订单，请先完成或取消后再下单");
        }
        MallStoreVo store = storeMapper.selectVoById(bo.getStoreId());
        if (store == null || !EnableStatusEnum.ENABLE.getCode().equals(store.getStatus())
            || !FLAG_YES.equals(store.getSupportPickup())) {
            throw new ServiceException("该门店不可自提");
        }
        List<MallOrderItem> items = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (AppOrderCreateBo.Item item : bo.getItems()) {
            MallGoodsVo goods = goodsMapper.selectVoById(item.getGoodsId());
            if (goods == null || !GoodsStatusEnum.ON_SHELF.getCode().equals(goods.getStatus())) {
                throw new ServiceException("商品不可购买");
            }
            BigDecimal subtotal = goods.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
                .setScale(2, RoundingMode.HALF_UP);
            totalAmount = totalAmount.add(subtotal);
            MallOrderItem orderItem = new MallOrderItem();
            orderItem.setOrderItemId(IdWorker.getId());
            orderItem.setGoodsId(goods.getGoodsId());
            orderItem.setGoodsNameEs(goods.getNameEs());
            orderItem.setGoodsNameZh(goods.getNameZh());
            orderItem.setGoodsNameEn(goods.getNameEn());
            orderItem.setImageOssId(goods.getCoverOssId());
            orderItem.setPrice(goods.getPrice());
            orderItem.setQuantity(item.getQuantity());
            orderItem.setSubtotalAmount(subtotal);
            items.add(orderItem);
        }
        for (MallOrderItem item : items) {
            if (!orderService.deductStock(item.getGoodsId(), item.getQuantity())) {
                throw new ServiceException("库存不足");
            }
        }
        BigDecimal ivaRate = MallStoreServiceImpl.resolveIvaRate(store.getIvaRate());
        BigDecimal subtotalAmount = totalAmount.divide(
            BigDecimal.ONE.add(ivaRate.divide(HUNDRED, 10, RoundingMode.HALF_UP)), 2, RoundingMode.HALF_UP);
        BigDecimal ivaAmount = totalAmount.subtract(subtotalAmount);
        MallOrder order = new MallOrder();
        order.setOrderId(IdWorker.getId());
        order.setOrderNo("MS" + DigestUtil.sha256Hex(store.getStoreId() + "|" + requestId)
            .substring(0, 24).toUpperCase());
        order.setPickupCode(generatePickupCode());
        order.setUserId(null);
        order.setStoreId(store.getStoreId());
        order.setStoreNameEs(store.getNameEs());
        order.setStoreNameZh(store.getNameZh());
        order.setStoreNameEn(store.getNameEn());
        order.setContactName("");
        order.setContactPhone("+" + phone.normalized());
        order.setContactPhoneHash(phone.hash());
        order.setContactPhoneRegion(phone.region());
        order.setTotalAmount(totalAmount);
        order.setIvaRate(ivaRate);
        order.setIvaAmount(ivaAmount);
        order.setSubtotalAmount(subtotalAmount);
        order.setCurrency(DEFAULT_CURRENCY);
        order.setInvoiceRequired(FLAG_NO);
        order.setPayType(payType);
        order.setStatus(installment ? OrderStatusEnum.PENDING_CREDIT.getCode() : OrderStatusEnum.UNPAID.getCode());
        order.setDownPayment(BigDecimal.ZERO);
        order.setInstallmentAmount(BigDecimal.ZERO);
        order.setInstallmentTerm(0);
        if (!installment) {
            order.setCollectionSource(StringUtils.blankToDefault(bo.getCollectionSource(), "OFFLINE"));
        }
        order.setVehicleVin(null);
        order.setSource("STORE_ASSISTED");
        order.setEmployeeId(employeeId);
        order.setStoreRequestId(requestId);
        order.setClaimStatus("UNCLAIMED");
        order.setCreateTime(MallTime.now());
        orderMapper.insert(order);
        items.forEach(item -> {
            item.setOrderId(order.getOrderId());
            item.setCreateTime(MallTime.now());
        });
        orderItemMapper.insertBatch(items);
        return order.getOrderId();
    }

    /** 代客订单在客户认领并保存真实资料后回填客户姓名，供渠道与展示使用。 */
    public void updateContactName(Long orderId, String contactName) {
        if (orderId == null || StringUtils.isBlank(contactName)) return;
        orderMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
            .set(MallOrder::getContactName, contactName.trim())
            .eq(MallOrder::getOrderId, orderId)
            .eq(MallOrder::getSource, "STORE_ASSISTED"));
    }

    private Long create(AppOrderCreateBo bo, Long ownerId, String storeRequestId) {
        // 1. 校验在前,保证数据不合法时不写入任何数据、不扣减库存
        validItems(bo.getItems());
        String payType = StringUtils.blankToDefault(bo.getPayType(), PayTypeEnum.CASH_ON_PICKUP.getCode());
        boolean installment = PayTypeEnum.INSTALLMENT.getCode().equals(payType);
        if (installment && !installmentProperties.getJourney().isEnabled()) {
            throw new ServiceException("分期新单暂未开放");
        }
        if (!installment && !PayTypeEnum.CASH_ON_PICKUP.getCode().equals(payType)) {
            throw new ServiceException("该支付方式暂不支持");
        }
        if (installment) {
            validInstallment(bo);
        }
        MallStoreVo store = storeMapper.selectVoById(bo.getStoreId());
        if (store == null || !EnableStatusEnum.ENABLE.getCode().equals(store.getStatus())
            || !FLAG_YES.equals(store.getSupportPickup())) {
            throw new ServiceException("该门店不可自提");
        }
        validInvoice(bo);

        // 2. 校验商品并计算金额(售价为含税价,总金额等于各商品小计之和)
        BigDecimal totalAmount = BigDecimal.ZERO;
        List<MallOrderItem> items = new ArrayList<>();
        MallGoodsVo firstGoods = null;
        for (AppOrderCreateBo.Item item : bo.getItems()) {
            MallGoodsVo goods = goodsMapper.selectVoById(item.getGoodsId());
            if (goods == null || !GoodsStatusEnum.ON_SHELF.getCode().equals(goods.getStatus())) {
                throw new ServiceException("商品不可购买");
            }
            if (firstGoods == null) {
                firstGoods = goods;
            }
            BigDecimal subtotal = goods.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
                .setScale(2, RoundingMode.HALF_UP);
            totalAmount = totalAmount.add(subtotal);
            MallOrderItem orderItem = new MallOrderItem();
            orderItem.setOrderItemId(IdWorker.getId());
            orderItem.setGoodsId(goods.getGoodsId());
            orderItem.setGoodsNameEs(goods.getNameEs());
            orderItem.setGoodsNameZh(goods.getNameZh());
            orderItem.setGoodsNameEn(goods.getNameEn());
            orderItem.setImageOssId(goods.getCoverOssId());
            orderItem.setPrice(goods.getPrice());
            orderItem.setQuantity(item.getQuantity());
            orderItem.setSubtotalAmount(subtotal);
            items.add(orderItem);
        }

        if (installment && bo.getDownPayment().compareTo(totalAmount) >= 0) {
            throw new ServiceException("首付金额不能大于或等于商品总价");
        }

        // 3. 扣减库存,库存不足时整体不创建订单
        for (MallOrderItem item : items) {
            if (!orderService.deductStock(item.getGoodsId(), item.getQuantity())) {
                throw new ServiceException("库存不足");
            }
        }

        // 4. 按自提门店的增值税率拆分税前金额与增值税额
        BigDecimal ivaRate = MallStoreServiceImpl.resolveIvaRate(store.getIvaRate());
        BigDecimal subtotalAmount = totalAmount.divide(
            BigDecimal.ONE.add(ivaRate.divide(HUNDRED, 10, RoundingMode.HALF_UP)), 2, RoundingMode.HALF_UP);
        BigDecimal ivaAmount = totalAmount.subtract(subtotalAmount);

        // 5. 保存订单与明细,商品和门店名称保存下单时的三种语言
        MallOrder order = new MallOrder();
        order.setOrderId(IdWorker.getId());
        order.setOrderNo(storeRequestId == null ? "MO" + IdWorker.getId()
            : "MS" + DigestUtil.sha256Hex(store.getStoreId() + "|" + storeRequestId).substring(0, 24).toUpperCase());
        order.setPickupCode(generatePickupCode());
        order.setUserId(ownerId);
        order.setStoreId(store.getStoreId());
        order.setStoreNameEs(store.getNameEs());
        order.setStoreNameZh(store.getNameZh());
        order.setStoreNameEn(store.getNameEn());
        order.setContactName(bo.getContactName());
        order.setContactPhone(bo.getContactPhone());
        order.setTotalAmount(totalAmount);
        order.setIvaRate(ivaRate);
        order.setIvaAmount(ivaAmount);
        order.setSubtotalAmount(subtotalAmount);
        order.setCurrency(DEFAULT_CURRENCY);
        order.setInvoiceRequired(invoiceFields(bo).isEmpty() ? FLAG_NO : FLAG_YES);
        order.setInvoiceRfc(bo.getInvoiceRfc());
        order.setInvoiceName(bo.getInvoiceName());
        order.setInvoiceTaxRegime(bo.getInvoiceTaxRegime());
        order.setInvoicePostalCode(bo.getInvoicePostalCode());
        order.setPayType(payType);
        order.setStatus(installment ? OrderStatusEnum.PENDING_CREDIT.getCode() : OrderStatusEnum.UNPAID.getCode());
        if (installment) {
            order.setDownPayment(bo.getDownPayment());
            order.setInstallmentAmount(totalAmount.subtract(bo.getDownPayment()));
            order.setInstallmentTerm(bo.getInstallmentTerm());
        }
        order.setUserRemark(bo.getUserRemark());
        order.setVehicleVin(bo.getVin());
        if (storeRequestId != null) {
            order.setSource("STORE_PC");
            order.setEmployeeId(ownerId);
            order.setStoreRequestId(storeRequestId);
        } else {
            order.setSource("CUSTOMER");
        }
        order.setCreateTime(MallTime.now());
        orderMapper.insert(order);
        items.forEach(item -> {
            item.setOrderId(order.getOrderId());
            item.setCreateTime(MallTime.now());
        });
        orderItemMapper.insertBatch(items);

        // 6. 分期订单下单后发起授信进件并记录授信申请编号
        if (installment) {
            String applyNo = mallCreditService.applyInstallmentCredit(order, bo, firstGoods);
            order.setCreditApplyNo(applyNo);
            orderMapper.updateById(order);
        }
        return order.getOrderId();
    }

    /**
     * 分页查询当前登录客户的订单
     *
     * @param status    订单状态筛选
     * @param pageQuery 分页参数
     * @return 订单分页列表
     */
    @Override
    public PageResult<MallOrderVo> queryMyPage(String status, PageQuery pageQuery) {
        Page<MallOrderVo> result = orderMapper.selectVoPage(pageQuery.build(), QueryBuilder.lambda(MallOrder.class)
            .eq(true, MallOrder::getUserId, currentUserId())
            .eqIfText(MallOrder::getStatus, status)
            .orderByDesc(MallOrder::getOrderId)
            .build());
        orderService.reconcileSettlementsOnRead(result.getRecords());
        orderService.fillItems(result.getRecords());
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    /**
     * 查询当前登录客户的订单详情
     *
     * @param orderId 订单ID
     * @return 订单详情
     */
    @Override
    public MallOrderVo queryMyById(Long orderId) {
        MallOrderVo order = orderService.queryById(orderId);
        if (order == null || !currentUserId().equals(order.getUserId())) {
            throw new ServiceException("订单不存在");
        }
        order.setFullPayStage(fullPayStage(order));
        return order;
    }

    private String fullPayStage(MallOrderVo order) {
        if (!"FULL".equals(order.getPayType()) || OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            return null;
        }
        List<com.folypay.mall.purchase.domain.MallCollectionOrder> collections = collectionOrderMapper == null
            ? List.of() : collectionOrderMapper.selectList(QueryBuilder.lambda(com.folypay.mall.purchase.domain.MallCollectionOrder.class)
                .eq(true, com.folypay.mall.purchase.domain.MallCollectionOrder::getOrderId, order.getOrderId()).build());
        List<com.folypay.mall.purchase.domain.MallOrderDelivery> deliveries = orderDeliveryMapper == null
            ? List.of() : orderDeliveryMapper.selectList(QueryBuilder.lambda(com.folypay.mall.purchase.domain.MallOrderDelivery.class)
                .eq(true, com.folypay.mall.purchase.domain.MallOrderDelivery::getOrderId, order.getOrderId()).build());
        boolean paid = collections.stream().anyMatch(item -> "SUCCESS".equals(item.getStatus()));
        boolean deliveryConfirmed = deliveries.stream().anyMatch(item -> "CONFIRMED".equals(item.getStatus()));
        if (OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus())
            || (paid && (deliveryConfirmed || order.getDeliverTime() != null))) {
            return "COMPLETED";
        }
        if (paid) {
            return "DELIVERY";
        }
        boolean paymentPending = collections.stream().anyMatch(item -> List.of("WAIT_CONFIRM", "CREATED",
            "WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING").contains(item.getStatus()));
        return paymentPending ? "PAYMENT_CONFIRM" : "PENDING_PAYMENT";
    }

    /**
     * 取消当前登录客户的待付款订单
     *
     * @param orderId 订单ID
     * @return 是否取消成功
     */
    @Override
    public Boolean cancel(Long orderId) {
        return orderService.cancelByCustomer(orderId);
    }

    /**
     * 校验购买的商品及数量:至少一件,数量为正整数
     */
    void validItems(List<AppOrderCreateBo.Item> items) {
        if (items == null || items.isEmpty()) {
            throw new ServiceException("购买的商品不能为空");
        }
        for (AppOrderCreateBo.Item item : items) {
            if (item.getGoodsId() == null || item.getQuantity() == null || item.getQuantity() <= 0) {
                throw new ServiceException("购买数量不合法");
            }
        }
    }

    /**
     * 校验分期下单要素:证件与期数必填,首付为非负数
     */
    void validInstallment(AppOrderCreateBo bo) {
        if (StringUtils.isBlank(bo.getDocumentType()) || StringUtils.isBlank(bo.getDocumentNumber())) {
            throw new ServiceException("分期支付需填写证件类型与证件号码");
        }
        if (bo.getInstallmentTerm() == null || bo.getInstallmentTerm() <= 0) {
            throw new ServiceException("分期期数不合法");
        }
        if (bo.getDownPayment() == null || bo.getDownPayment().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("首付金额不合法");
        }
    }

    /**
     * 校验发票信息:填写税号时税号、名称、税务身份、税务地址邮编均必填
     */
    void validInvoice(AppOrderCreateBo bo) {
        if (invoiceFields(bo).isEmpty()) {
            return;
        }
        if (invoiceFields(bo).size() < 4 || StringUtils.isBlank(bo.getInvoiceRfc())) {
            throw new ServiceException("发票信息不完整,请填写税号、名称、税务身份和税务地址邮编");
        }
    }

    /**
     * 统计已填写的发票字段
     */
    private List<String> invoiceFields(AppOrderCreateBo bo) {
        List<String> filled = new ArrayList<>();
        if (StringUtils.isNotBlank(bo.getInvoiceRfc())) {
            filled.add(bo.getInvoiceRfc());
        }
        if (StringUtils.isNotBlank(bo.getInvoiceName())) {
            filled.add(bo.getInvoiceName());
        }
        if (StringUtils.isNotBlank(bo.getInvoiceTaxRegime())) {
            filled.add(bo.getInvoiceTaxRegime());
        }
        if (StringUtils.isNotBlank(bo.getInvoicePostalCode())) {
            filled.add(bo.getInvoicePostalCode());
        }
        return filled;
    }

    /**
     * 生成取货码:6位数字,与已有取货码重复时重新生成
     */
    String generatePickupCode() {
        for (int i = 0; i < PICKUP_CODE_MAX_RETRY; i++) {
            String code = RandomUtil.randomNumbers(PICKUP_CODE_LENGTH);
            if (!orderMapper.lambda()
                .eq(MallOrder::getPickupCode, code)
                .exists()) {
                return code;
            }
        }
        throw new ServiceException("取货码生成失败,请重试");
    }

    /**
     * 当前登录客户的账号ID
     */
    Long currentUserId() {
        return LoginHelper.getUserId();
    }

}
