package com.folypay.credit.core.payment;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 渠道文件/查询快照版本与记录；缺少版本或结果不完整时批次不得完成。 */
@Data
public class PaymentSettlementResponse {
    private String snapshotVersion;
    private String fileRef;
    private List<PaymentSettlementRecord> records = new ArrayList<>();
}
