package org.dromara.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.credit.domain.CreditApply;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 授信申请业务对象 credit_apply
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = CreditApply.class, reverseConvertGenerate = false)
public class CreditApplyBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long applyId;

    /**
     * 授信申请编号
     */
    private String applyNo;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 产品ID
     */
    private Long productId;

    /**
     * 申请额度
     */
    private BigDecimal applyAmount;

    /**
     * 币种
     */
    private String currency;

    /**
     * 申请期限(期数)
     */
    private Integer applyTerm;

    /**
     * 贷款用途
     */
    private String purpose;

    /**
     * 进件渠道
     */
    private String applyChannel;

    /**
     * 申请IP
     */
    private String applyIp;

    /**
     * 设备指纹
     */
    private String deviceId;

    /**
     * 征信评分
     */
    private Integer buroScore;

    /**
     * 风控评分
     */
    private Integer riskScore;

    /**
     * 风控结果
     */
    private String riskResult;

    /**
     * 核准额度
     */
    private BigDecimal approveAmount;

    /**
     * 核准期限
     */
    private Integer approveTerm;

    /**
     * 审批人
     */
    private String approver;

    /**
     * 审批时间
     */
    private LocalDateTime approveTime;

    /**
     * 审批意见
     */
    private String approveOpinion;

    /**
     * 授信到期日
     */
    private LocalDateTime expireDate;

    /**
     * 合作方请求流水号
     */
    private String partnerReqNo;

    /**
     * 流程状态
     */
    private String processStatus;

    /**
     * 业务状态
     */
    private String bizStatus;

    /**
     * 备注
     */
    private String remark;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
