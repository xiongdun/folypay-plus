package com.folypay.mall.domain.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 后台商城全款收款详情；敏感联系信息已脱敏，不包含凭证和原始渠道报文。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MallCollectionOrderOpsDetailVo extends MallCollectionOrderOpsVo {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long purchaseProcessId;
    private Long customerUserId;
    private Long storeId;
    private String storeNameZh;
    private String storeNameEs;
    private String storeNameEn;
    private String contactName;
    private String contactPhone;
    private String requestId;
    private LocalDateTime expiresAt;
    private Long registeredByEmployeeId;
    private Long confirmedByCustomerId;
    private LocalDateTime rejectedAt;
    private String rejectReason;
    private List<MallCollectionGoodsOpsVo> goods = new ArrayList<>();
    private List<MallCollectionRefundOpsVo> refunds = new ArrayList<>();
}
