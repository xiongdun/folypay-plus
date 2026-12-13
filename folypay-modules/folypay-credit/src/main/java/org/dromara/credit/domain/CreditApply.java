package org.dromara.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.mybatis.core.domain.BaseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 授信申请 credit_apply
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_apply")
public class CreditApply extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "apply_id")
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
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;

}
