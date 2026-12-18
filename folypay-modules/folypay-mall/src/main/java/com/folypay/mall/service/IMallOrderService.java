package com.folypay.mall.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.mall.domain.bo.MallOrderBo;
import com.folypay.mall.domain.vo.MallOrderVo;

/**
 * 后台订单Service接口
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface IMallOrderService {

    /**
     * 分页查询订单列表(含明细)
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 订单分页列表
     */
    PageResult<MallOrderVo> queryPageList(MallOrderBo bo, PageQuery pageQuery);

    /**
     * 查询订单详情(含明细)
     *
     * @param orderId 订单ID
     * @return 订单详情
     */
    MallOrderVo queryById(Long orderId);

    /**
     * 将订单标记为已完成,订单须处于待付款状态
     *
     * @param orderId 订单ID
     * @return 是否处理成功
     */
    Boolean complete(Long orderId);

    /**
     * 分期订单交付: 门店确认交付时触发用信放款,订单须处于已授信状态
     *
     * @param orderId 订单ID
     * @return 是否处理成功
     */
    Boolean deliver(Long orderId);

    /**
     * 后台取消订单,订单须处于待付款状态,取消后把占用的商品库存加回
     *
     * @param orderId      订单ID
     * @param cancelReason 取消原因
     * @return 是否处理成功
     */
    Boolean cancel(Long orderId, String cancelReason);

    /**
     * 客户取消本人的订单,不是本人的订单按不存在处理,取消后把占用的商品库存加回
     *
     * @param orderId 订单ID
     * @return 是否处理成功
     */
    Boolean cancelByCustomer(Long orderId);
}
