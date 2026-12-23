package com.folypay.mall.purchase.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** 流程详情统一进度：下一步只用于展示，命令仍由各领域重新校验。 */
@Data
public class PurchaseProgressVo implements Serializable {

    private String processNo;
    private String lifecycleStatus;
    private String stage;
    private String nextAction;
    private List<String> allowedActions = new ArrayList<>();
    private List<PurchaseOrderVo> orders = new ArrayList<>();
    private Long pendingCollectionId;
    private Long pendingDeliveryId;
    private String creditNextStep;
}
