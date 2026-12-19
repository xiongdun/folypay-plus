package com.folypay.mall.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 客户分期订单归属门禁,所有旅程查询和命令共用。
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Component
@RequiredArgsConstructor
class AppInstallmentOrderAccess {

    private final MallOrderMapper orderMapper;

    /**
     * 仅按订单号和当前客户查询,跨客户统一按订单不存在处理。
     */
    MallOrder requireOwnedInstallment(String orderNo, Long userId) {
        MallOrder order = orderMapper.selectOne(QueryBuilder.lambda(MallOrder.class)
            .eq(MallOrder::getOrderNo, orderNo)
            .eq(MallOrder::getUserId, userId)
            .build());
        if (order == null) {
            throw new ServiceException("订单不存在");
        }
        if (!PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())) {
            throw new ServiceException("订单不存在分期旅程");
        }
        return order;
    }
}
