package org.dromara.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.MapstructUtils;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import org.dromara.credit.domain.CreditProduct;
import org.dromara.credit.domain.bo.CreditProductBo;
import org.dromara.credit.domain.vo.CreditProductVo;
import org.dromara.credit.enums.ProductStatusEnum;
import org.dromara.credit.mapper.CreditProductMapper;
import org.dromara.credit.service.ICreditProductService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 信贷产品 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class CreditProductServiceImpl extends ServiceImpl<CreditProductMapper, CreditProduct> implements ICreditProductService {

    private final CreditProductMapper productMapper;

    /**
     * select page product list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<CreditProductVo> selectPageProductList(CreditProductBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<CreditProduct> lqw = buildQueryWrapper(bo);
        Page<CreditProductVo> page = productMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * select product by id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public CreditProductVo selectProductById(Long productId) {
        return productMapper.selectVoById(productId);
    }

    /**
     * select product list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<CreditProductVo> selectProductList(CreditProductBo bo) {
        return productMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<CreditProduct> buildQueryWrapper(CreditProductBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(CreditProduct.class)
            .likeIfText(CreditProduct::getProductName, bo.getProductName())
            .eqIfText(CreditProduct::getProductCode, bo.getProductCode())
            .eqIfText(CreditProduct::getProductType, bo.getProductType())
            .eqIfText(CreditProduct::getBizStatus, bo.getBizStatus())
            .betweenParams(CreditProduct::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(CreditProduct::getProductId)
            .build();
    }

    /**
     * insert product
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void insertProduct(CreditProductBo bo) {
        if (!checkProductCodeUnique(bo)) {
            throw new ServiceException("新增产品失败,产品编码已存在");
        }
        CreditProduct product = MapstructUtils.convert(bo, CreditProduct.class);
        product.setBizStatus(ProductStatusEnum.DRAFT.getCode());
        productMapper.insert(product);
    }

    /**
     * update product
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void updateProduct(CreditProductBo bo) {
        if (!checkProductCodeUnique(bo)) {
            throw new ServiceException("修改产品失败,产品编码已存在");
        }
        CreditProduct product = MapstructUtils.convert(bo, CreditProduct.class);
        productMapper.updateById(product);
    }

    /**
     * delete product by ids
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void deleteProductByIds(List<Long> productIds) {
        productMapper.deleteByIds(productIds);
    }

    /**
     * check product code unique
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean checkProductCodeUnique(CreditProductBo bo) {
        boolean exist = productMapper.lambda()
            .eq(CreditProduct::getProductCode, bo.getProductCode())
            .neIfPresent(CreditProduct::getProductId, bo.getProductId())
            .exists();
        return !exist;
    }

    /**
     * on shelf
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void onShelf(Long productId) {
        updateBizStatus(productId, ProductStatusEnum.ON_SHELF);
    }

    /**
     * off shelf
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void offShelf(Long productId) {
        updateBizStatus(productId, ProductStatusEnum.OFF_SHELF);
    }

    private void updateBizStatus(Long productId, ProductStatusEnum status) {
        CreditProduct product = new CreditProduct();
        product.setProductId(productId);
        product.setBizStatus(status.getCode());
        productMapper.updateById(product);
    }

}
