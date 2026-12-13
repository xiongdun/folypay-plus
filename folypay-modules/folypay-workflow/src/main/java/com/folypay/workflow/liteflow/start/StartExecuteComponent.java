package com.folypay.workflow.liteflow.start;

import cn.hutool.core.collection.CollUtil;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.enums.BusinessStatusEnum;
import com.folypay.common.core.exception.ServiceException;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.enums.TaskStatus;
import org.dromara.warm.flow.core.workflow.command.StartCommand;
import org.dromara.warm.flow.core.workflow.context.OperatorContext;
import org.dromara.warm.flow.core.workflow.result.WorkflowResult;
import org.dromara.warm.flow.core.entity.Instance;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.core.service.InsService;
import org.dromara.warm.flow.core.service.TaskService;
import org.dromara.warm.flow.orm.entity.FlowTask;
import com.folypay.workflow.api.domain.RemoteStartProcessReturn;
import com.folypay.workflow.common.ConditionalOnEnable;
import com.folypay.workflow.domain.FlowInstanceBizExt;
import com.folypay.workflow.domain.context.StartProcessContext;
import com.folypay.workflow.mapper.FlwInstanceBizExtMapper;

import java.util.List;

/**
 * 启动流程实例并构建返回结果。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ConditionalOnEnable
@RequiredArgsConstructor
@LiteflowComponent("startExecute")
public class StartExecuteComponent extends NodeComponent {

    private final InsService insService;
    private final TaskService taskService;
    private final FlwInstanceBizExtMapper flwInstanceBizExtMapper;

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        StartProcessContext context = getContextBean(StartProcessContext.class);
        StartCommand command = new StartCommand();
        command.setBusinessId(context.getBusinessId());
        command.setFlowCode(context.getStartProcessBo().getFlowCode());
        command.setOperator(new OperatorContext(context.getStartProcessBo().getHandler()));
        command.setVariables(context.getVariables());
        command.setFlowStatus(BusinessStatusEnum.DRAFT.getStatus());
        command.setTaskStatus(TaskStatus.PASS.getKey());
        WorkflowResult result = FlowEngine.workflow().start(command);
        Instance instance = insService.getById(result.getInstanceId());
        context.setInstance(instance);
        saveBizExt(context, instance);

        List<Task> taskList = taskService.list(new FlowTask().setInstanceId(instance.getId()));
        if (CollUtil.isEmpty(taskList)) {
            throw new ServiceException("流程启动失败，未生成任务");
        }
        if (taskList.size() > 1) {
            throw new ServiceException("请检查流程第一个环节是否为申请人！");
        }
        context.setTaskList(taskList);
        RemoteStartProcessReturn startProcessReturn = new RemoteStartProcessReturn();
        startProcessReturn.setProcessInstanceId(instance.getId());
        startProcessReturn.setTaskId(taskList.getFirst().getId());
        context.setStartProcessReturn(startProcessReturn);
    }

    private void saveBizExt(StartProcessContext context, Instance instance) {
        FlowInstanceBizExt bizExt = context.getBizExt();
        bizExt.setInstanceId(instance.getId());
        bizExt.setBusinessId(instance.getBusinessId());
        flwInstanceBizExtMapper.saveOrUpdateByInstanceId(bizExt);
    }

}
