package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.bo.MallOrderBo;
import com.folypay.mall.domain.vo.MallOrderItemVo;
import com.folypay.mall.domain.vo.MallOrderVo;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.common.satoken.utils.LoginHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 订单Service业务层处理(后台查询与处理、订单取消与库存回补)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class MallOrderServiceImpl implements IMallOrderService {

    /**
     * 取消方:后台
     */
    static final String CANCEL_BY_ADMIN = "ADMIN";
    /**
     * 取消方:客户
     */
    static final String CANCEL_BY_CUSTOMER = "CUSTOMER";

    private final MallOrderMapper orderMapper;
    private final MallOrderItemMapper orderItemMapper;
    private final MallGoodsMapper goodsMapper;
    private final MallCreditService mallCreditService;

    /**
     * 分页查询订单列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 订单分页列表
     */
    @Override
    public PageResult<MallOrderVo> queryPageList(MallOrderBo bo, PageQuery pageQuery) {
        Page<MallOrderVo> result = orderMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        fillItems(result.getRecords());
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    private LambdaQueryWrapper<MallOrder> buildQueryWrapper(MallOrderBo bo) {
        return QueryBuilder.lambda(MallOrder.class)
            .likeIfText(MallOrder::getOrderNo, bo.getOrderNo())
            .eqIfPresent(MallOrder::getUserId, bo.getUserId())
            .eqIfPresent(MallOrder::getStoreId, bo.getStoreId())
            .eqIfText(MallOrder::getStatus, bo.getStatus())
            .eqIfText(MallOrder::getPayType, bo.getPayType())
            .orderByDesc(MallOrder::getOrderId)
            .build();
    }

    /**
     * 查询订单详情
     *
     * @param orderId 订单ID
     * @return 订单详情
     */
    @Override
    public MallOrderVo queryById(Long orderId) {
        MallOrderVo order = orderMapper.selectVoById(orderId);
        if (order != null) {
            fillItems(List.of(order));
        }
        return order;
    }

    /**
     * 将订单标记为已完成
     *
     * @param orderId 订单ID
     * @return 是否处理成功
     */
    @Override
    public Boolean complete(Long orderId) {
        MallOrder order = requireUnpaid(orderId);
        order.setStatus(OrderStatusEnum.COMPLETED.getCode());
        order.setFinishTime(MallTime.now());
        return orderMapper.updateById(order) > 0;
    }

    /**
     * 分期订单交付: 门店确认交付时触发用信放款,订单须处于已授信状态
     *
     * @param orderId 订单ID
     * @return 是否处理成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deliver(Long orderId) {
        MallOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new ServiceException("订单不存在");
        }
        if (!OrderStatusEnum.CREDIT_APPROVED.getCode().equals(order.getStatus())) {
            throw new ServiceException("当前订单状态不允许交付,状态:" + order.getStatus());
        }
        mallCreditService.applyInstallmentLoan(order);
        order.setFinishTime(MallTime.now());
        return orderMapper.updateById(order) > 0;
    }

    /**
     * 后台取消订单
     *
     * @param orderId      订单ID
     * @param cancelReason 取消原因
     * @return 是否处理成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean cancel(Long orderId, String cancelReason) {
        return doCancel(orderId, CANCEL_BY_ADMIN, cancelReason);
    }

    /**
     * 客户取消本人的订单,不是本人的订单按不存在处理
     *
     * @param orderId 订单ID
     * @return 是否处理成功
     */
    @Transactional(rollbackFor = Exception.class)
    public Boolean cancelByCustomer(Long orderId) {
        MallOrder order = orderMapper.selectById(orderId);
        if (order == null || !LoginHelper.getUserId().equals(order.getUserId())) {
            throw new ServiceException("订单不存在");
        }
        return doCancel(orderId, CANCEL_BY_CUSTOMER, null);
    }

    private Boolean doCancel(Long orderId, String cancelBy, String cancelReason) {
        MallOrder order = requireUnpaid(orderId);
        order.setStatus(OrderStatusEnum.CANCELLED.getCode());
        order.setCancelTime(MallTime.now());
        order.setCancelBy(cancelBy);
        order.setCancelReason(cancelReason);
        boolean flag = orderMapper.updateById(order) > 0;
        if (flag) {
            restoreStock(orderId);
        }
        return flag;
    }

    /**
     * 取消或完成前的状态校验:只有待付款订单可以处理
     */
    private MallOrder requireUnpaid(Long orderId) {
        MallOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new ServiceException("订单不存在");
        }
        if (!OrderStatusEnum.UNPAID.getCode().equals(order.getStatus())) {
            throw new ServiceException("当前订单状态不允许该操作,状态:" + order.getStatus());
        }
        return order;
    }

    /**
     * 扣减商品库存,库存不足时不扣减并返回 false
     *
     * @param goodsId  商品ID
     * @param quantity 购买数量
     * @return 是否扣减成功
     */
    boolean deductStock(Long goodsId, int quantity) {
        return goodsMapper.lambda()
            .setDecrBy(true, MallGoods::getStockQuantity, quantity)
            .eq(MallGoods::getGoodsId, goodsId)
            .ge(MallGoods::getStockQuantity, quantity)
            .update();
    }

    /**
     * 把订单占用的商品库存加回
     *
     * @param orderId 订单ID
     */
    void restoreStock(Long orderId) {
        List<MallOrderItem> items = orderItemMapper.selectList(QueryBuilder.lambda(MallOrderItem.class)
            .eq(true, MallOrderItem::getOrderId, orderId)
            .build());
        for (MallOrderItem item : items) {
            goodsMapper.lambda()
                .setIncrBy(true, MallGoods::getStockQuantity, item.getQuantity())
                .eq(MallGoods::getGoodsId, item.getGoodsId())
                .update();
        }
    }

    /**
     * 为订单列表批量填充明细
     */
    void fillItems(List<MallOrderVo> orders) {
        if (orders == null || orders.isEmpty()) {
            return;
        }
        List<Long> orderIds = orders.stream().map(MallOrderVo::getOrderId).toList();
        Map<Long, List<MallOrderItemVo>> itemMap = orderItemMapper.selectVoList(
                QueryBuilder.lambda(MallOrderItem.class).in(true, MallOrderItem::getOrderId, orderIds).build()).stream()
            .collect(Collectors.groupingBy(MallOrderItemVo::getOrderId));
        orders.forEach(order -> order.setItems(itemMap.getOrDefault(order.getOrderId(), List.of())));
    }

}
