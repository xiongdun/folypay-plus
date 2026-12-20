package com.folypay.credit.admin.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.admin.domain.bo.CreditAdminCommandBo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.domain.bo.CreditProductBo;
import com.folypay.credit.domain.vo.CreditProductVo;
import com.folypay.credit.service.ICreditProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 产品运营读接口与生命周期命令边界。
 */
@Service
@RequiredArgsConstructor
public class CreditProductAdminService {

    private final ICreditProductService productService;
    private final CreditAdminCommandExecutor commandExecutor;

    public PageResult<CreditProductVo> page(CreditProductBo bo, PageQuery pageQuery) {
        return productService.selectPageProductList(bo, pageQuery);
    }

    public CreditProductVo detail(Long productId) {
        CreditProductVo vo = productId == null ? null : productService.selectProductById(productId);
        if (vo == null) {
            throw new ServiceException("产品不存在");
        }
        return vo;
    }

    public void create(CreditProductBo bo) {
        productService.insertProduct(bo);
    }

    public void update(CreditProductBo bo) {
        if (bo.getProductId() == null) {
            throw new ServiceException("productId不能为空");
        }
        productService.updateProduct(bo);
    }

    public CreditCommandReceiptVo onShelf(Long productId, CreditAdminCommandBo bo, String actorId) {
        return lifecycle(productId, "PRODUCT_ON_SHELF", bo, actorId, "上架");
    }

    public CreditCommandReceiptVo offShelf(Long productId, CreditAdminCommandBo bo, String actorId) {
        return lifecycle(productId, "PRODUCT_OFF_SHELF", bo, actorId, "下架");
    }

    public CreditCommandReceiptVo archive(Long productId, CreditAdminCommandBo bo, String actorId) {
        return lifecycle(productId, "PRODUCT_ARCHIVE", bo, actorId, "归档");
    }

    private CreditCommandReceiptVo lifecycle(Long productId, String action, CreditAdminCommandBo bo,
                                             String actorId, String label) {
        if (productId == null) {
            throw new ServiceException("productId不能为空");
        }
        if (bo.getReason() == null || bo.getReason().isBlank()) {
            throw new ServiceException(label + "原因不能为空");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("expectedVersion", bo.getExpectedVersion());
        payload.put("reason", bo.getReason());
        return commandExecutor.execute(bo.getRequestId(), action, productId, actorId, payload, () -> {
            if ("PRODUCT_ON_SHELF".equals(action)) {
                productService.onShelf(productId, bo.getExpectedVersion());
            } else if ("PRODUCT_OFF_SHELF".equals(action)) {
                productService.offShelf(productId, bo.getExpectedVersion());
            } else if ("PRODUCT_ARCHIVE".equals(action)) {
                productService.archive(productId, bo.getExpectedVersion());
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("productId", productId);
            result.put("action", action);
            result.put("rowVersion", detail(productId).getRowVersion());
            return result;
        });
    }
}
