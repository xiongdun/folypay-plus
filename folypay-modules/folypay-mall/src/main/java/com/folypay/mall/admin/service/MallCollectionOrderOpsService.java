package com.folypay.mall.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.bo.MallCollectionOrderOpsBo;
import com.folypay.mall.domain.vo.MallCollectionGoodsOpsVo;
import com.folypay.mall.domain.vo.MallCollectionOrderOpsDetailVo;
import com.folypay.mall.domain.vo.MallCollectionOrderOpsVo;
import com.folypay.mall.domain.vo.MallCollectionRefundOpsVo;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallCollectionOrder;
import com.folypay.mall.purchase.domain.MallCollectionRefund;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallCollectionRefundMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 商城全款收款后台只读查询；不提供任何资金状态变更命令。 */
@Service
@RequiredArgsConstructor
public class MallCollectionOrderOpsService {

    private final MallCollectionOrderMapper collectionMapper;
    private final MallCollectionRefundMapper refundMapper;
    private final MallOrderMapper orderMapper;
    private final MallOrderItemMapper orderItemMapper;

    public PageResult<MallCollectionOrderOpsVo> queryPage(MallCollectionOrderOpsBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<MallCollectionOrder> wrapper = wrapper(bo);
        Page<MallCollectionOrder> page = collectionMapper.selectPage(pageQuery.build(), wrapper);
        List<Long> orderIds = page.getRecords().stream().map(MallCollectionOrder::getOrderId)
            .filter(Objects::nonNull).distinct().toList();
        Map<Long, MallOrder> orders = orderIds.isEmpty() ? Map.of()
            : orderMapper.selectBatchIds(orderIds).stream()
                .collect(Collectors.toMap(MallOrder::getOrderId, Function.identity(), (left, right) -> left));
        List<MallCollectionOrderOpsVo> rows = page.getRecords().stream()
            .map(item -> toListVo(item, orders.get(item.getOrderId()))).toList();
        return PageResult.build(rows, page.getTotal());
    }

    public MallCollectionOrderOpsDetailVo getDetail(Long collectionId) {
        if (collectionId == null) {
            throw new ServiceException("收款记录ID不能为空");
        }
        MallCollectionOrder collection = collectionMapper.selectById(collectionId);
        if (collection == null) {
            throw new ServiceException("商城收款记录不存在");
        }
        MallOrder order = collection.getOrderId() == null ? null : orderMapper.selectById(collection.getOrderId());
        MallCollectionOrderOpsDetailVo vo = new MallCollectionOrderOpsDetailVo();
        copyListFields(vo, collection, order);
        vo.setPurchaseProcessId(collection.getPurchaseProcessId());
        vo.setCustomerUserId(collection.getCustomerUserId());
        vo.setStoreId(collection.getStoreId());
        if (order != null) {
            vo.setStoreNameZh(order.getStoreNameZh());
            vo.setStoreNameEs(order.getStoreNameEs());
            vo.setStoreNameEn(order.getStoreNameEn());
            vo.setContactName(maskName(order.getContactName()));
            vo.setContactPhone(maskPhone(order.getContactPhone()));
        }
        vo.setRequestId(collection.getRequestId());
        vo.setExpiresAt(collection.getExpiresAt());
        vo.setRegisteredByEmployeeId(collection.getRegisteredByEmployeeId());
        vo.setConfirmedByCustomerId(collection.getConfirmedByCustomerId());
        vo.setRejectedAt(collection.getRejectedAt());
        vo.setRejectReason(collection.getRejectReason());
        vo.setGoods(goods(collection.getOrderId()));
        vo.setRefunds(refunds(collectionId));
        return vo;
    }

    private LambdaQueryWrapper<MallCollectionOrder> wrapper(MallCollectionOrderOpsBo bo) {
        MallCollectionOrderOpsBo query = bo == null ? new MallCollectionOrderOpsBo() : bo;
        LambdaQueryWrapper<MallCollectionOrder> wrapper = QueryBuilder.lambda(MallCollectionOrder.class)
            .eqIfText(MallCollectionOrder::getSourceType, query.getSourceType())
            .eqIfText(MallCollectionOrder::getChannel, query.getChannel())
            .eqIfText(MallCollectionOrder::getProvider, query.getProvider())
            .eqIfText(MallCollectionOrder::getStatus, query.getStatus())
            .orderByDesc(MallCollectionOrder::getCreateTime, MallCollectionOrder::getCollectionId)
            .build();
        if (query.getBeginTime() != null) {
            wrapper.ge(MallCollectionOrder::getCreateTime, query.getBeginTime());
        }
        if (query.getEndTime() != null) {
            wrapper.le(MallCollectionOrder::getCreateTime, query.getEndTime());
        }
        if (StringUtils.isNotBlank(query.getBusinessNo())) {
            String keyword = query.getBusinessNo().trim();
            wrapper.and(item -> item.like(MallCollectionOrder::getCollectionNo, keyword)
                .or().like(MallCollectionOrder::getOrderNo, keyword)
                .or().like(MallCollectionOrder::getChannelTradeNo, keyword)
                .or().like(MallCollectionOrder::getRequestId, keyword));
        }
        return wrapper;
    }

    private MallCollectionOrderOpsVo toListVo(MallCollectionOrder collection, MallOrder order) {
        MallCollectionOrderOpsVo vo = new MallCollectionOrderOpsVo();
        copyListFields(vo, collection, order);
        return vo;
    }

    private void copyListFields(MallCollectionOrderOpsVo vo, MallCollectionOrder collection, MallOrder order) {
        vo.setCollectionId(collection.getCollectionId());
        vo.setCollectionNo(collection.getCollectionNo());
        vo.setOrderId(collection.getOrderId());
        vo.setOrderNo(collection.getOrderNo());
        vo.setSourceType(collection.getSourceType());
        vo.setChannel(collection.getChannel());
        vo.setProvider(collection.getProvider());
        vo.setAmount(collection.getAmount());
        vo.setCurrency(collection.getCurrency());
        vo.setStatus(collection.getStatus());
        vo.setChannelTradeNo(collection.getChannelTradeNo());
        vo.setRegisteredAt(collection.getRegisteredAt());
        vo.setConfirmedAt(collection.getConfirmedAt());
        vo.setPaidAt(collection.getPaidAt());
        vo.setFailureCode(collection.getFailureCode());
        vo.setFailureMessage(collection.getFailureMessage());
        vo.setCreateTime(collection.getCreateTime());
        if (order != null) {
            vo.setOrderStatus(order.getStatus());
            vo.setPayType(order.getPayType());
        }
    }

    private List<MallCollectionGoodsOpsVo> goods(Long orderId) {
        if (orderId == null) {
            return List.of();
        }
        return orderItemMapper.lambda().eq(MallOrderItem::getOrderId, orderId)
            .orderByAsc(MallOrderItem::getOrderItemId).list().stream().map(item -> {
                MallCollectionGoodsOpsVo vo = new MallCollectionGoodsOpsVo();
                vo.setGoodsId(item.getGoodsId());
                vo.setGoodsNameZh(item.getGoodsNameZh());
                vo.setGoodsNameEs(item.getGoodsNameEs());
                vo.setGoodsNameEn(item.getGoodsNameEn());
                vo.setQuantity(item.getQuantity());
                vo.setPrice(item.getPrice());
                vo.setSubtotalAmount(item.getSubtotalAmount());
                return vo;
            }).toList();
    }

    private List<MallCollectionRefundOpsVo> refunds(Long collectionId) {
        return refundMapper.lambda().eq(MallCollectionRefund::getCollectionId, collectionId)
            .orderByDesc(MallCollectionRefund::getRefundId).list().stream().map(refund -> {
                MallCollectionRefundOpsVo vo = new MallCollectionRefundOpsVo();
                vo.setRefundId(refund.getRefundId());
                vo.setRefundNo(refund.getRefundNo());
                vo.setAmount(refund.getAmount());
                vo.setCurrency(refund.getCurrency());
                vo.setSourceType(refund.getSourceType());
                vo.setChannel(refund.getChannel());
                vo.setStatus(refund.getStatus());
                vo.setRequestId(refund.getRequestId());
                vo.setRegisteredByEmployeeId(refund.getRegisteredByEmployeeId());
                vo.setRegisteredAt(refund.getRegisteredAt());
                vo.setConfirmedByCustomerId(refund.getConfirmedByCustomerId());
                vo.setConfirmedAt(refund.getConfirmedAt());
                vo.setChannelRefundNo(refund.getChannelRefundNo());
                vo.setPaidAt(refund.getPaidAt());
                vo.setFailureMessage(refund.getFailureMessage());
                vo.setCreateTime(refund.getCreateTime());
                return vo;
            }).toList();
    }

    private String maskName(String value) {
        if (StringUtils.isBlank(value)) {
            return "*";
        }
        return value.strip().substring(0, 1) + "**";
    }

    private String maskPhone(String value) {
        if (StringUtils.isBlank(value) || value.length() < 7) {
            return "***";
        }
        return value.substring(0, 3) + "****" + value.substring(value.length() - 2);
    }
}
