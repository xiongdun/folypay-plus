package com.folypay.mall.store.service;

import lombok.Data;

/** 渠道车辆或交付调用回执，UNKNOWN 只能通过原请求查单恢复。 */
@Data
public class StoreChannelResult {
    private String status;
    private String externalId;
    private String message;
}
