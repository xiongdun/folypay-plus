package com.folypay.mall.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.mall.domain.bo.MallBannerBo;
import com.folypay.mall.domain.vo.MallBannerVo;

import java.util.Collection;
import java.util.List;

/**
 * 轮播图Service接口
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface IMallBannerService {

    /**
     * 查询轮播图
     *
     * @param bannerId 主键
     * @return 轮播图
     */
    MallBannerVo queryById(Long bannerId);

    /**
     * 分页查询轮播图列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 轮播图分页列表
     */
    PageResult<MallBannerVo> queryPageList(MallBannerBo bo, PageQuery pageQuery);

    /**
     * 查询启用的轮播图,按显示顺序排列
     *
     * @return 启用的轮播图列表
     */
    List<MallBannerVo> queryEnabledList();

    /**
     * 新增轮播图
     *
     * @param bo 轮播图
     * @return 是否新增成功
     */
    Boolean insertByBo(MallBannerBo bo);

    /**
     * 修改轮播图
     *
     * @param bo 轮播图
     * @return 是否修改成功
     */
    Boolean updateByBo(MallBannerBo bo);

    /**
     * 校验并批量删除轮播图
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
