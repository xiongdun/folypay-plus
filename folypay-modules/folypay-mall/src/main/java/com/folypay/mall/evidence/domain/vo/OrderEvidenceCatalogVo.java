package com.folypay.mall.evidence.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/** 订单影像证据分类目录。 */
@Data
public class OrderEvidenceCatalogVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String orderNo;

    private List<OrderEvidenceCategoryVo> categories;
}
