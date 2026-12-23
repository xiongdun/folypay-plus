package com.folypay.credit.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.domain.bo.CreditProductBo;
import com.folypay.credit.domain.vo.CreditProductVo;

import java.util.List;

/**
 * 信贷产品 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface ICreditProductService {

    /**
     * 分页查询产品列表
     */
    PageResult<CreditProductVo> selectPageProductList(CreditProductBo bo, PageQuery pageQuery);

    /**
     * 根据产品ID查询产品信息
     */
    CreditProductVo selectProductById(Long productId);

    /**
     * 查询产品列表
     */
    List<CreditProductVo> selectProductList(CreditProductBo bo);

    /**
     * 新增产品(默认草稿状态)
     */
    void insertProduct(CreditProductBo bo);

    /**
     * 修改产品
     */
    void updateProduct(CreditProductBo bo);

    /**
     * 批量删除产品
     */
    void deleteProductByIds(List<Long> productIds);

    /**
     * 校验产品编码是否唯一
     *
     * @return true唯一 false已存在
     */
    boolean checkProductCodeUnique(CreditProductBo bo);

    /**
     * 产品上架
     */
    void onShelf(Long productId);

    /**
     * 产品下架
     */
    void offShelf(Long productId);

    /**
     * 产品上架（带乐观版本）：校验配置完整性，仅草稿/下架可上架。
     */
    void onShelf(Long productId, String expectedVersion);

    /**
     * 产品下架（带乐观版本）：保留历史合同、借据和审计，仅停止用于新申请。
     */
    void offShelf(Long productId, String expectedVersion);

    /**
     * 产品归档（带乐观版本）：仅下架或草稿可归档，不删除业务历史。
     */
    void archive(Long productId, String expectedVersion);

}
