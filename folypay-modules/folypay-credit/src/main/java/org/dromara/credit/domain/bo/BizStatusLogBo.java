package org.dromara.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.credit.domain.BizStatusLog;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 单据状态变更记录业务对象 biz_status_log
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = BizStatusLog.class, reverseConvertGenerate = false)
public class BizStatusLogBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long logId;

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
     * 状态字段
     */
    private String field;

    /**
     * 变更前状态
     */
    private String fromStatus;

    /**
     * 变更后状态
     */
    private String toStatus;

    /**
     * 变更原因
     */
    private String changeReason;

    /**
     * 操作人
     */
    private String operator;

    /**
     * 备注
     */
    private String remark;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
