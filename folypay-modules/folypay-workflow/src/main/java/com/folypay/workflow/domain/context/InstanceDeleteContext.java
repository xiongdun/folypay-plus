package com.folypay.workflow.domain.context;

import lombok.Data;
import org.dromara.warm.flow.orm.entity.FlowInstance;

import java.util.Collection;
import java.util.List;

/**
 * 删除流程实例 LiteFlow 上下文。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
public class InstanceDeleteContext {

    /**
     * 按业务 id 删除时的业务 id 集合。
     */
    private final List<String> businessIds;

    /**
     * 按实例 id 删除时的实例 id 集合。
     */
    private final Collection<Long> instanceIds;

    /**
     * 是否删除历史实例及其历史任务数据。
     */
    private final boolean history;

    /**
     * 待删除流程实例。
     */
    private List<FlowInstance> flowInstances;

    /**
     * 实际执行删除的实例 id。
     */
    private List<Long> deleteInstanceIds;

    /**
     * 删除结果。
     */
    private boolean result;

    /**
     * by business ids
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public static InstanceDeleteContext byBusinessIds(List<String> businessIds) {
        return new InstanceDeleteContext(businessIds, null, false);
    }

    /**
     * by instance ids
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public static InstanceDeleteContext byInstanceIds(Collection<Long> instanceIds) {
        return new InstanceDeleteContext(null, instanceIds, false);
    }

    /**
     * by history instance ids
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public static InstanceDeleteContext byHistoryInstanceIds(Collection<Long> instanceIds) {
        return new InstanceDeleteContext(null, instanceIds, true);
    }

}
