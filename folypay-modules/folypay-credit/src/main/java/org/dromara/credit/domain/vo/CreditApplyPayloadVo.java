package org.dromara.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.credit.domain.CreditApplyPayload;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 进件原始报文快照视图对象 credit_apply_payload
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditApplyPayload.class)
public class CreditApplyPayloadVo implements Serializable {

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
     * 创建时间
     */
    private LocalDateTime createTime;

}
