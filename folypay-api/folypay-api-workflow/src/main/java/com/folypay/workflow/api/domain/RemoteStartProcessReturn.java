package com.folypay.workflow.api.domain;


import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 启动流程返回对象
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
public class RemoteStartProcessReturn implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程实例id
     */
    private Long processInstanceId;

    /**
     * 任务id
     */
    private Long taskId;

}
