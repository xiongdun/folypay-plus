package com.folypay.mall.purchase.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 一次性到店凭证；明文只在本响应返回。 */
@Data
public class VisitPassVo implements Serializable {

    private String processNo;
    private String passCode;
    private LocalDateTime expiresAt;
    private Integer generation;
}
