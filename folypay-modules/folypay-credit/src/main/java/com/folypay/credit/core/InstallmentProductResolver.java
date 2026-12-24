package com.folypay.credit.core;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.enums.ProductStatusEnum;
import com.folypay.credit.enums.ProductTypeEnum;
import com.folypay.credit.mapper.CreditProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 从信贷产品库解析当前适用的消费分期产品。
 */
@Component
@RequiredArgsConstructor
public class InstallmentProductResolver {

    private final CreditProductMapper productMapper;

    /**
     * 按产品类型、上架状态、币种、有效期及金额/期限区间筛选，最近上架的产品优先。
     */
    public CreditProduct resolve(String currency, BigDecimal amount, Integer term) {
        if (amount == null || amount.signum() <= 0 || term == null || term <= 0) {
            throw new ServiceException("分期授信申请的金额或期数不合法");
        }
        String normalizedCurrency = StringUtils.blankToDefault(currency, "MXN");
        LocalDateTime now = LocalDateTime.now();
        CreditProduct product = productMapper.selectOne(Wrappers.<CreditProduct>lambdaQuery()
            .eq(CreditProduct::getProductType, ProductTypeEnum.INSTALLMENT.getCode())
            .eq(CreditProduct::getBizStatus, ProductStatusEnum.ON_SHELF.getCode())
            .eq(CreditProduct::getCurrency, normalizedCurrency)
            .and(w -> w.isNull(CreditProduct::getMinAmount).or().le(CreditProduct::getMinAmount, amount))
            .and(w -> w.isNull(CreditProduct::getMaxAmount).or().ge(CreditProduct::getMaxAmount, amount))
            .and(w -> w.isNull(CreditProduct::getMinTerm).or().le(CreditProduct::getMinTerm, term))
            .and(w -> w.isNull(CreditProduct::getMaxTerm).or().ge(CreditProduct::getMaxTerm, term))
            .and(w -> w.isNull(CreditProduct::getEffectiveDate).or().le(CreditProduct::getEffectiveDate, now))
            .and(w -> w.isNull(CreditProduct::getExpireDate).or().ge(CreditProduct::getExpireDate, now))
            .orderByDesc(CreditProduct::getUpdateTime)
            .orderByDesc(CreditProduct::getProductId)
            .last("limit 1"));
        if (product == null) {
            throw new ServiceException("未找到可用的消费分期授信产品");
        }
        return product;
    }
}
