package com.folypay.resource.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.mybatis.core.domain.BaseEntity;

/**
 * 消息记录表 sys_message
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_message")
public class SysMessage extends BaseEntity {

    @TableId(value = "message_id")
    private Long messageId;

    private String category;

    private String type;

    private String source;

    private String title;

    private String message;

    private String content;

    private String dataJson;

    private String path;

    private String sendUserIds;
}
