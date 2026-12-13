package com.folypay.mall.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.mall.domain.bo.MallGoodsBo;
import com.folypay.mall.domain.vo.MallGoodsVo;

import java.util.Collection;

/**
 * 商品Service接口
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface IMallGoodsService {

    /**
     * 查询商品
     *
     * @param goodsId 主键
     * @return 商品
     */
    MallGoodsVo queryById(Long goodsId);

    /**
     * 分页查询商品列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 商品分页列表
     */
    PageResult<MallGoodsVo> queryPageList(MallGoodsBo bo, PageQuery pageQuery);

    /**
     * 新增商品(新商品默认未上架)
     *
     * @param bo 商品
     * @return 是否新增成功
     */
    Boolean insertByBo(MallGoodsBo bo);

    /**
     * 修改商品
     *
     * @param bo 商品
     * @return 是否修改成功
     */
    Boolean updateByBo(MallGoodsBo bo);

    /**
     * 校验并批量删除商品
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
