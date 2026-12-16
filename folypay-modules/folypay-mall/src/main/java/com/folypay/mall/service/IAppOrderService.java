package com.folypay.mall.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.mall.domain.bo.AppOrderCreateBo;
import com.folypay.mall.domain.vo.MallOrderVo;

/**
 * 对客订单Service接口(创建到店付款的订单/我的订单/取消订单)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface IAppOrderService {

    /**
     * 创建到店付款的订单:校验商品、库存、门店、发票信息,扣减库存,保存下单时的商品与门店名称
     *
     * @param bo 下单参数
     * @return 订单ID
     */
    Long create(AppOrderCreateBo bo);

    /**
     * 分页查询当前登录客户的订单
     *
     * @param status     订单状态筛选,可为空
     * @param pageQuery  分页参数
     * @return 订单分页列表
     */
    PageResult<MallOrderVo> queryMyPage(String status, PageQuery pageQuery);

    /**
     * 查询当前登录客户的订单详情,不是本人的订单按不存在处理
     *
     * @param orderId 订单ID
     * @return 订单详情
     */
    MallOrderVo queryMyById(Long orderId);

    /**
     * 取消当前登录客户的待付款订单
     *
     * @param orderId 订单ID
     * @return 是否取消成功
     */
    Boolean cancel(Long orderId);
}
