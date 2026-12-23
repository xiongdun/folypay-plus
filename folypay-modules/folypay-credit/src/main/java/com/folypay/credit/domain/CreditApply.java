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
     * 商城登录客户账户ID(版本化新流程的业务归属；旧申请为空)
     */
    private Long mallUserId;

    /**
     * 版本化申请的商城订单稳定键，仅新流程写入；用于一订单一申请，旧申请为空
     */
    private String versionedBusinessKey;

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
     * 首付金额(分期场景)
     */
    private BigDecimal downPayment;

    /**
     * 关联商品ID(分期场景)
     */
    private Long goodsId;

    /**
     * 关联商品名称快照(分期场景)
     */
    private String goodsName;

    /**
     * 商城订单编号(分期场景)
     */
    private String mallOrderNo;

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
     * 风险决策ID
     */
    private Long riskDecisionId;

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
     * 风险建议额度
     */
    private BigDecimal riskSuggestAmount;

    /**
     * 风险建议期限
     */
    private Integer riskSuggestTerm;

    /**
     * 风险建议年利率
     */
    private BigDecimal riskSuggestRate;

    /**
     * 最终批准年利率
     */
    private BigDecimal approveRate;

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
     * 取消请求编号(商城订单取消重试保持不变)
     */
    private String cancelRequestId;

    /**
     * 授信取消时间
     */
    private LocalDateTime cancelTime;

    /**
     * 授信取消原因
     */
    private String cancelReason;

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
