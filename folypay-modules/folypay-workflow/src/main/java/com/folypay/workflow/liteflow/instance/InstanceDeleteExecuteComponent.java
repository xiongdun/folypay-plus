package com.folypay.workflow.liteflow.instance;

import cn.hutool.core.collection.CollUtil;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.utils.StreamUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.service.InsService;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.dromara.warm.flow.orm.mapper.FlowTaskMapper;
import com.folypay.workflow.common.ConditionalOnEnable;
import org.dromara.warm.flow.core.enums.TaskStatus;
import com.folypay.workflow.domain.context.InstanceDeleteContext;

import java.util.List;
import java.util.Objects;

/**
 * 执行流程实例删除。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ConditionalOnEnable
@RequiredArgsConstructor
@LiteflowComponent("instanceDeleteExecute")
public class InstanceDeleteExecuteComponent extends NodeComponent {

    private final InsService insService;
    private final FlowHisTaskMapper flowHisTaskMapper;
    private final FlowTaskMapper flowTaskMapper;

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        InstanceDeleteContext context = getContextBean(InstanceDeleteContext.class);
        deleteCopyUsers(context.getDeleteInstanceIds());
        if (!context.isHistory()) {
            context.setResult(insService.remove(context.getDeleteInstanceIds()));
            return;
        }
        List<FlowTask> flowTaskList = flowTaskMapper.selectList(QueryBuilder.lambda(FlowTask.class)
            .in(FlowTask::getInstanceId, context.getDeleteInstanceIds())
            .build());
        if (CollUtil.isNotEmpty(flowTaskList)) {
            FlowEngine.userService().deleteByTaskIds(StreamUtils.toList(flowTaskList, FlowTask::getId));
        }
        FlowEngine.taskService().deleteByInsIds(context.getDeleteInstanceIds());
        FlowEngine.hisTaskService().deleteByInsIds(context.getDeleteInstanceIds());
        FlowEngine.insService().removeByIds(context.getDeleteInstanceIds());
        context.setResult(true);
    }

    /**
     * 删除流程实例产生的抄送人员关联。
     *
     * @param instanceIds 流程实例 ID 集合
     */
    private void deleteCopyUsers(List<Long> instanceIds) {
        List<FlowHisTask> copyTasks = flowHisTaskMapper.selectList(QueryBuilder.lambda(FlowHisTask.class)
            .in(FlowHisTask::getInstanceId, instanceIds)
            .eq(FlowHisTask::getFlowStatus, TaskStatus.COPY.getKey())
            .build());
        if (CollUtil.isEmpty(copyTasks)) {
            return;
        }
        List<Long> copyTaskIds = copyTasks.stream()
            .map(FlowHisTask::getId)
            .filter(Objects::nonNull)
            .distinct()
            .toList();
        if (CollUtil.isNotEmpty(copyTaskIds)) {
            FlowEngine.userService().deleteByTaskIds(copyTaskIds);
        }
    }

}
