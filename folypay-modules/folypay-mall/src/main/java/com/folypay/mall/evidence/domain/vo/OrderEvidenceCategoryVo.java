package com.folypay.mall.evidence.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/** 按分类聚合的订单影像列表。 */
@Data
public class OrderEvidenceCategoryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** IDENTITY_DOCUMENT、LIVENESS、SIGNATURE、VEHICLE。 */
    private String category;

    private List<OrderEvidenceAssetVo> items;
}
