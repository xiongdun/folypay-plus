package com.folypay.credit.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 结构化申请行为事件上报回执。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
public class CreditBehaviorEventReceiptVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String batchNo;
    private boolean accepted;
    private int receivedCount;
    private int insertedCount;
    private int duplicateCount;
    private LocalDateTime receivedTime;
}
