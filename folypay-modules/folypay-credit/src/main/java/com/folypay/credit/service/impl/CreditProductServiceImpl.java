package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.bo.CreditProductBo;
import com.folypay.credit.domain.vo.CreditProductVo;
import com.folypay.credit.enums.ProductStatusEnum;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.service.ICreditProductService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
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
        Page<CreditProductVo> page = productMapper.selectAdminPage(pageQuery.build(), lqw);
        page.getRecords().forEach(this::applyRowVersion);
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
        CreditProductVo vo = productMapper.selectAdminById(productId);
        applyRowVersion(vo);
        return vo;
    }

    /**
     * select product list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<CreditProductVo> selectProductList(CreditProductBo bo) {
        List<CreditProductVo> list = productMapper.selectAdminList(buildQueryWrapper(bo));
        list.forEach(this::applyRowVersion);
        return list;
    }

    private LambdaQueryWrapper<CreditProduct> buildQueryWrapper(CreditProductBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(CreditProduct.class)
            .likeIfText(CreditProduct::getProductName, bo.getProductName())
            .eqIfText(CreditProduct::getProductCode, bo.getProductCode())
            .eqIfText(CreditProduct::getProductType, bo.getProductType())
            .eqIfText(CreditProduct::getBizStatus, bo.getBizStatus())
            .betweenParams(CreditProduct::getCreateTime, params, "beginTime", "endTime")
            .orderByDesc(CreditProduct::getProductId)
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
        CreditProduct existing = bo.getProductId() == null ? null : productMapper.selectAdminEntityById(bo.getProductId());
        if (existing == null) {
            throw new ServiceException("产品不存在");
        }
        if (ProductStatusEnum.ON_SHELF.getCode().equals(existing.getBizStatus())
            || ProductStatusEnum.ARCHIVED.getCode().equals(existing.getBizStatus())) {
            throw new ServiceException("上架或已归档产品不允许直接编辑，请先下架/新建版本");
        }
        requireVersion(existing, bo.getExpectedVersion());
        if (!checkProductCodeUnique(bo)) {
            throw new ServiceException("修改产品失败,产品编码已存在");
        }
        CreditProduct product = MapstructUtils.convert(bo, CreditProduct.class);
        // 状态只能走专用生命周期命令，编辑表单不可借更新接口改状态。
        product.setBizStatus(existing.getBizStatus());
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
        onShelf(productId, null);
    }

    /**
     * off shelf
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void offShelf(Long productId) {
        offShelf(productId, null);
    }

    @Override
    public void onShelf(Long productId, String expectedVersion) {
        changeBizStatus(productId, List.of(ProductStatusEnum.DRAFT, ProductStatusEnum.OFF_SHELF),
            ProductStatusEnum.ON_SHELF, expectedVersion, true);
    }

    @Override
    public void offShelf(Long productId, String expectedVersion) {
        changeBizStatus(productId, List.of(ProductStatusEnum.ON_SHELF),
            ProductStatusEnum.OFF_SHELF, expectedVersion, false);
    }

    @Override
    public void archive(Long productId, String expectedVersion) {
        changeBizStatus(productId, List.of(ProductStatusEnum.DRAFT, ProductStatusEnum.OFF_SHELF),
            ProductStatusEnum.ARCHIVED, expectedVersion, false);
    }

    private void changeBizStatus(Long productId, List<ProductStatusEnum> allowedFrom,
                                 ProductStatusEnum target, String expectedVersion, boolean validateCompleteness) {
        CreditProduct product = productId == null ? null : productMapper.selectAdminEntityById(productId);
        if (product == null) {
            throw new ServiceException("产品不存在");
        }
        boolean transitionAllowed = allowedFrom.stream()
            .anyMatch(status -> status.getCode().equals(product.getBizStatus()));
        if (!transitionAllowed) {
            throw new ServiceException("当前产品状态不允许" + target.name() + ":" + product.getBizStatus());
        }
        if (expectedVersion != null && !expectedVersion.isBlank()) {
            requireVersion(product, expectedVersion);
        }
        if (validateCompleteness) {
            validateForOnShelf(product);
        }
        boolean updated = productMapper.lambdaUpdate()
            .set(CreditProduct::getBizStatus, target.getCode())
            .set(CreditProduct::getUpdateTime, LocalDateTime.now())
            .eq(CreditProduct::getProductId, productId)
            .eq(CreditProduct::getBizStatus, product.getBizStatus())
            .eq(product.getUpdateTime() != null, CreditProduct::getUpdateTime, product.getUpdateTime())
            .update();
        if (!updated) {
            throw new ServiceException("产品状态已被并发修改，请刷新后重试");
        }
    }

    /**
     * 上架前校验成本披露、额度、期限、还款方式和渠道是否完整且在有效区间。
     */
    public void validateForOnShelf(CreditProduct product) {
        List<String> missing = new ArrayList<>();
        if (product.getCurrency() == null || product.getCurrency().isBlank()) missing.add("币种");
        if (product.getCreditMode() == null || product.getCreditMode().isBlank()) missing.add("额度模式");
        if (product.getMinAmount() == null) missing.add("最小额度");
        if (product.getMaxAmount() == null) missing.add("最大额度");
        if (product.getMinTerm() == null) missing.add("最小期限");
        if (product.getMaxTerm() == null) missing.add("最大期限");
        if (product.getInterestRate() == null) missing.add("年利率");
        if (product.getCatRate() == null) missing.add("CAT");
        if (product.getOverdueRate() == null) missing.add("逾期罚息利率");
        if (product.getTaxRate() == null) missing.add("IVA 税率");
        if (product.getRepayMethod() == null || product.getRepayMethod().isBlank()) missing.add("还款方式");
        if (product.getSupportChannels() == null || product.getSupportChannels().isBlank()) missing.add("还款渠道");
        if (!missing.isEmpty()) {
            throw new ServiceException("产品配置不完整，缺少:" + String.join("、", missing));
        }
        if (product.getMinAmount().compareTo(BigDecimal.ZERO) < 0
            || product.getMaxAmount().compareTo(BigDecimal.ZERO) <= 0
            || product.getMinAmount().compareTo(product.getMaxAmount()) > 0) {
            throw new ServiceException("产品额度区间配置非法");
        }
        if (product.getMinTerm() <= 0 || product.getMaxTerm() <= 0
            || product.getMinTerm() > product.getMaxTerm()) {
            throw new ServiceException("产品期限区间配置非法");
        }
        if (product.getInterestRate().compareTo(BigDecimal.ZERO) < 0
            || product.getCatRate().compareTo(BigDecimal.ZERO) < 0
            || product.getOverdueRate().compareTo(BigDecimal.ZERO) < 0
            || product.getTaxRate().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("产品利率、CAT、罚息或税率不能为负数");
        }
    }

    private void requireVersion(CreditProduct product, String expectedVersion) {
        if (expectedVersion == null || expectedVersion.isBlank()) {
            return;
        }
        LocalDateTime current = product.getUpdateTime();
        boolean same;
        try {
            same = current != null && current.equals(LocalDateTime.parse(expectedVersion.trim()));
        } catch (DateTimeParseException exception) {
            same = current != null && expectedVersion.trim().equals(current.toString());
        }
        if (!same) {
            throw new ServiceException("产品版本已变化，请刷新后重试");
        }
    }

    private void applyRowVersion(CreditProductVo vo) {
        if (vo != null && vo.getUpdateTime() != null) {
            vo.setRowVersion(vo.getUpdateTime().toString());
        }
    }

}
