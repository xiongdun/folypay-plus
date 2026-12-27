package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 商城客户行为事件上报回执。
 *
 * @author xiongdun
 * @since 2026/12/27
 */
@Data
public class RemoteCreditBehaviorReceiptVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String batchNo;

    private boolean accepted;

    private int receivedCount;

    private int insertedCount;

    private int duplicateCount;

    private LocalDateTime receivedTime;
}
