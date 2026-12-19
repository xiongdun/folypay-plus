package com.folypay.mall.domain.vo;

import com.folypay.mall.domain.MallInstallmentSubmission;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 正式资料提交回执
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
@AutoMapper(target = MallInstallmentSubmission.class)
public class AppInstallmentSubmissionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 商城订单编号 */
    private String mallOrderNo;

    /** 原授信申请编号 */
    private String creditApplyNo;

    /** 客户端请求流水号 */
    private String requestId;

    /** 提交状态(PENDING/ACCEPTED/PROCESSING/REJECTED/UNKNOWN) */
    private String status;

    /** 是否命中已有幂等记录 */
    private Boolean duplicated;

    /** 首次正式受理时间 */
    private LocalDateTime acceptedTime;

    /** 不含敏感报文的结果摘要 */
    private String message;
}
