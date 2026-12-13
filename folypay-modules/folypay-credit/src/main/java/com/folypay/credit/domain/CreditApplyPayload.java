package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.mybatis.core.domain.BaseEntity;

import java.time.LocalDateTime;

/**
 * 进件原始报文快照 credit_apply_payload
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_apply_payload")
public class CreditApplyPayload extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "id")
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
     * 备注
     */
    private String remark;

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;

}
