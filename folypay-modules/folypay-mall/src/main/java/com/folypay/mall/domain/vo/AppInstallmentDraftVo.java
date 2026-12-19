package com.folypay.mall.domain.vo;

import com.folypay.mall.domain.MallInstallmentDraft;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 客户分步草稿视图
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
@AutoMapper(target = MallInstallmentDraft.class)
public class AppInstallmentDraftVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 商城订单ID */
    private Long orderId;

    /** 草稿分步 */
    private String section;

    /** 分步JSON内容 */
    private String content;

    /** 当前乐观锁版本 */
    private Integer version;

    /** 是否存在已受理或结果未知的正式提交,是则只读 */
    private Boolean readOnly;

    /** 最近更新时间 */
    private LocalDateTime updateTime;
}
