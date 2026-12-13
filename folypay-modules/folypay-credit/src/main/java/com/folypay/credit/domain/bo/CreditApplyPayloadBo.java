package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditApplyPayload;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 进件原始报文快照业务对象 credit_apply_payload
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditApplyPayload.class, reverseConvertGenerate = false)
public class CreditApplyPayloadBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long id;

    /**
     * 授信申请ID
     */
    private Long applyId;

    /**
     * 自然人客户ID
     */
    private Long customerId;

    /**
     * 请求流水号(幂等键)
     */
    private String seqNo;

    /**
     * 合作方请求流水号
     */
    private String partnerReqNo;

    /**
     * 原始进件报文JSON
     */
    private String payload;

    /**
     * 接收时间
     */
    private LocalDateTime receiveTime;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
