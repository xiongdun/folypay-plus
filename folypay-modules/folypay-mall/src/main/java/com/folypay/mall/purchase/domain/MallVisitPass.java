package com.folypay.mall.purchase.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 客户一次性到店凭证,只保存 SHA-256 摘要。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_visit_pass")
public class MallVisitPass extends BaseEntity {

    /** 凭证ID */
    @TableId(value = "pass_id")
    private Long passId;
    /** 流程ID,一个流程仅保留当前凭证行 */
    private Long processId;
    /** 客户账号ID */
    private Long customerUserId;
    /** 绑定目标门店ID */
    private Long storeId;
    /** 明文凭证SHA-256摘要 */
    private String passHash;
    /** 重新生成次数 */
    private Integer generation;
    /** ACTIVE/CONSUMED/SUPERSEDED */
    private String status;
    /** 过期时间 */
    private LocalDateTime expiresAt;
    /** 核验消费时间 */
    private LocalDateTime consumedAt;
    /** 消费员工ID */
    private Long consumedByEmployeeId;
    /** 乐观锁版本 */
    @Version
    private Integer version;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
