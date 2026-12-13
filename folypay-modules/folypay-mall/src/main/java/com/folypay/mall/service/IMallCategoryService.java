package com.folypay.mall.service;

import com.folypay.mall.domain.bo.MallCategoryBo;
import com.folypay.mall.domain.vo.MallCategoryVo;

import java.util.Collection;
import java.util.List;

/**
 * 商品分类Service接口
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface IMallCategoryService {

    /**
     * 查询商品分类
     *
     * @param categoryId 主键
     * @return 商品分类
     */
    MallCategoryVo queryById(Long categoryId);

    /**
     * 查询商品分类列表(最多两级,按上级分类与显示顺序排列)
     *
     * @param bo 查询条件
     * @return 商品分类列表
     */
    List<MallCategoryVo> queryList(MallCategoryBo bo);

    /**
     * 新增商品分类
     *
     * @param bo 商品分类
     * @return 是否新增成功
     */
    Boolean insertByBo(MallCategoryBo bo);

    /**
     * 修改商品分类
     *
     * @param bo 商品分类
     * @return 是否修改成功
     */
    Boolean updateByBo(MallCategoryBo bo);

    /**
     * 校验并批量删除商品分类,分类下仍有二级分类或商品时拒绝删除
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
