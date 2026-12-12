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
 * @author folypay
 */
@RequiredArgsConstructor
@Service
public class CreditProductServiceImpl extends ServiceImpl<CreditProductMapper, CreditProduct> implements ICreditProductService {

    private final CreditProductMapper productMapper;

    @Override
    public PageResult<CreditProductVo> selectPageProductList(CreditProductBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<CreditProduct> lqw = buildQueryWrapper(bo);
        Page<CreditProductVo> page = productMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public CreditProductVo selectProductById(Long productId) {
        return productMapper.selectVoById(productId);
    }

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

    @Override
    public void insertProduct(CreditProductBo bo) {
        if (!checkProductCodeUnique(bo)) {
            throw new ServiceException("新增产品失败,产品编码已存在");
        }
        CreditProduct product = MapstructUtils.convert(bo, CreditProduct.class);
        product.setBizStatus(ProductStatusEnum.DRAFT.getCode());
        productMapper.insert(product);
    }

    @Override
    public void updateProduct(CreditProductBo bo) {
        if (!checkProductCodeUnique(bo)) {
            throw new ServiceException("修改产品失败,产品编码已存在");
        }
        CreditProduct product = MapstructUtils.convert(bo, CreditProduct.class);
        productMapper.updateById(product);
    }

    @Override
    public void deleteProductByIds(List<Long> productIds) {
        productMapper.deleteByIds(productIds);
    }

    @Override
    public boolean checkProductCodeUnique(CreditProductBo bo) {
        boolean exist = productMapper.lambda()
            .eq(CreditProduct::getProductCode, bo.getProductCode())
            .neIfPresent(CreditProduct::getProductId, bo.getProductId())
            .exists();
        return !exist;
    }

    @Override
    public void onShelf(Long productId) {
        updateBizStatus(productId, ProductStatusEnum.ON_SHELF);
    }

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
