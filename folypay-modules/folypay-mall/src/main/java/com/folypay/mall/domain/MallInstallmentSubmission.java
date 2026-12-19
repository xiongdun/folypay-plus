package com.folypay.mall.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 正式资料提交幂等记录 mall_installment_submission
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_installment_submission")
public class MallInstallmentSubmission extends BaseEntity {

    /** 提交记录ID */
    @TableId(value = "submission_id")
    private Long submissionId;

    /** 商城订单ID */
    private Long orderId;

    /** 商城订单编号 */
    private String orderNo;

    /** 下单客户账号ID */
    private Long userId;

    /** 客户端请求流水号 */
    private String requestId;

    /** 原申请编号,正式资料提交不得创建第二份申请 */
    private String creditApplyNo;

    /** 原始进件报文,由MyBatis字段加密处理器加密存储 */
    @EncryptField
    private String requestPayload;

    /** 原始进件报文SHA-256,用于识别同键不同报文 */
    private String payloadHash;

    /** 提交状态(PENDING/ACCEPTED/PROCESSING/REJECTED/UNKNOWN) */
    private String status;

    /** credit受理回执(不含敏感原始报文) */
    private String resultPayload;

    /** 最近错误摘要,不保存敏感报文 */
    private String resultMessage;

    /** 首次正式受理时间 */
    private LocalDateTime acceptedTime;

    /** 乐观锁版本 */
    @Version
    private Integer version;
}
