package com.folypay.mall.domain.bo;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 后台商城全款收款只读查询条件。 */
@Data
public class MallCollectionOrderOpsBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 模糊匹配收款单号、订单号、渠道流水或请求号。 */
    private String businessNo;
    private String sourceType;
    private String channel;
    private String provider;
    private String status;
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}
