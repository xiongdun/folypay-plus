package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.FlowNodeLog;

import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 流程节点执行记录业务对象 flow_node_log
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = FlowNodeLog.class, reverseConvertGenerate = false)
public class FlowNodeLogBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long logId;

    /**
     * 流程链编码
     */
    private String chainCode;

    /**
     * 业务类型
     */
    private String bizType;

    /**
     * 业务单据ID
     */
    private Long bizId;

    /**
     * 业务单据号
     */
    private String bizNo;

    /**
     * 节点ID
     */
    private String nodeId;

    /**
     * 节点名称
     */
    private String nodeName;

    /**
     * 节点执行顺序
     */
    private Integer nodeSeq;

    /**
     * 节点状态
     */
    private String nodeStatus;

    /**
     * 入参快照(json)
     */
    private String inputData;

    /**
     * 出参快照(json)
     */
    private String outputData;

    /**
     * 失败原因
     */
    private String errorMsg;

    /**
     * 耗时(毫秒)
     */
    private Long costTime;

    /**
     * 开始时间
     */
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    private LocalDateTime endTime;

    /**
     * 备注
     */
    private String remark;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
