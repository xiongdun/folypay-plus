package com.folypay.credit.admin.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 信贷管理命令幂等回执。
 */
@Data
@TableName("credit_admin_command")
public class CreditAdminCommand {

    @TableId(value = "command_id")
    private Long commandId;

    private String requestId;

    private String commandType;

    private Long businessId;

    private String actorId;

    private String requestHash;

    private String status;

    private String resultJson;

    private String errorMessage;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
