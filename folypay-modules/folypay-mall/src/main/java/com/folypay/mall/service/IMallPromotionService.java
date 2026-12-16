package com.folypay.mall.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.mall.domain.bo.MallPromotionBo;
import com.folypay.mall.domain.vo.MallPromotionVo;

import java.util.Collection;
import java.util.List;

/**
 * 促销活动Service接口
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface IMallPromotionService {

    /**
     * 查询促销活动(含关联的商品ID列表)
     *
     * @param promotionId 主键
     * @return 促销活动
     */
    MallPromotionVo queryById(Long promotionId);

    /**
     * 分页查询促销活动列表(含关联的商品ID列表)
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 促销活动分页列表
     */
    PageResult<MallPromotionVo> queryPageList(MallPromotionBo bo, PageQuery pageQuery);

    /**
     * 查询当前进行中且已启用的促销活动(按墨西哥城时间判断)
     *
     * @return 进行中的促销活动列表
     */
    List<MallPromotionVo> queryOngoingList();

    /**
     * 新增促销活动并保存关联商品
     *
     * @param bo 促销活动
     * @return 是否新增成功
     */
    Boolean insertByBo(MallPromotionBo bo);

    /**
     * 修改促销活动并替换关联商品
     *
     * @param bo 促销活动
     * @return 是否修改成功
     */
    Boolean updateByBo(MallPromotionBo bo);

    /**
     * 校验并批量删除促销活动,同时删除其关联商品
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
