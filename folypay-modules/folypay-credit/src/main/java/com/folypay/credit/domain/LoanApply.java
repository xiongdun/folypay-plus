package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.mybatis.core.domain.BaseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用信申请 loan_apply
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("loan_apply")
public class LoanApply extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "loan_apply_id")
    private Long loanApplyId;

    /**
     * 用信申请编号
     */
    private String applyNo;

    /**
     * 关联授信合同ID
     */
    private Long creditContractId;

    /**
     * 额度账户ID
     */
    private Long lineId;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 产品ID
     */
    private Long productId;

    /**
     * 借款金额
     */
    private BigDecimal loanAmount;

    /**
     * 币种
     */
    private String currency;

    /**
     * 借款期数
     */
    private Integer loanTerm;

    /**
     * 还款方式
     */
    private String repayMethod;

    /**
     * 执行年利率
     */
    private BigDecimal interestRate;

    /**
     * 借款用途
     */
    private String purpose;

    /**
     * 进件渠道
     */
    private String applyChannel;

    /**
     * 设备指纹
     */
    private String deviceId;

    /**
     * 风险决策ID
     */
    private Long riskDecisionId;

    /**
     * 风险评分
     */
    private Integer riskScore;

    /**
     * 风险结果
     */
    private String riskResult;

    /**
     * 风险处理状态
     */
    private String riskProcessStatus;

    /**
     * 风险最终结论标记(Y/N)
     */
    private String riskFinalFlag;

    /**
     * 必要风险原因摘要
     */
    private String riskReasonSummary;

    /**
     * 风险决策开始时固定的用信快照(JSON)
     */
    private String riskSnapshot;

    /**
     * 用信快照SHA-256
     */
    private String riskSnapshotHash;

    /**
     * 用信快照固定时间
     */
    private LocalDateTime riskSnapshotTime;

    /**
     * 风险决策有效期截止时间
     */
    private LocalDateTime riskDecisionExpireTime;

    /**
     * 风险最终批准金额
     */
    private BigDecimal approvedAmount;

    /**
     * 风险最终批准期限
     */
    private Integer approvedTerm;

    /**
     * 风险最终批准利率
     */
    private BigDecimal approvedRate;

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
     * 合作方请求流水号(商城订单编号)
     */
    private String partnerReqNo;

    /**
     * 用信请求编号(商城交付重试保持不变)
     */
    private String loanRequestId;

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
