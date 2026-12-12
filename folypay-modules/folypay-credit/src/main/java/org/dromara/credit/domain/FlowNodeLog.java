package org.dromara.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.mybatis.core.domain.BaseEntity;

import java.time.LocalDateTime;

/**
 * 流程节点执行记录 flow_node_log
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("flow_node_log")
public class FlowNodeLog extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "log_id")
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
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;

}
