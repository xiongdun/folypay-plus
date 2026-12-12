package org.dromara.workflow.api;

import lombok.extern.slf4j.Slf4j;
import org.dromara.workflow.api.domain.RemoteCompleteTask;
import org.dromara.workflow.api.domain.RemoteStartProcess;
import org.dromara.workflow.api.domain.RemoteStartProcessReturn;
import org.dromara.workflow.api.domain.StartMessageEventDTO;
import org.dromara.workflow.api.domain.StartTimerEventDTO;
import org.dromara.workflow.api.domain.TriggerMessageEventDTO;

import java.util.List;
import java.util.Map;

/**
 * 工作流服务(降级处理)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
public class RemoteWorkflowServiceMock implements RemoteWorkflowService {

    /**
     * delete instance
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean deleteInstance(List<String> businessIds) {
        log.warn("服务调用异常 -> 降级处理");
        return false;
    }

    /**
     * get business status by task id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String getBusinessStatusByTaskId(Long taskId) {
        log.warn("服务调用异常 -> 降级处理");
        return null;
    }

    /**
     * get business status
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String getBusinessStatus(String businessId) {
        log.warn("服务调用异常 -> 降级处理");
        return null;
    }

    /**
     * set variable
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void setVariable(Long instanceId, Map<String, Object> variable) {
        log.warn("服务调用异常 -> 降级处理");
    }

    /**
     * instance variable
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Map<String, Object> instanceVariable(Long instanceId) {
        log.warn("服务调用异常 -> 降级处理");
        return null;
    }

    /**
     * get instance id by business id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Long getInstanceIdByBusinessId(String businessId) {
        log.warn("服务调用异常 -> 降级处理");
        return null;
    }

    /**
     * start work flow
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RemoteStartProcessReturn startWorkFlow(RemoteStartProcess startProcess) {
        log.warn("服务调用异常 -> 降级处理");
        return null;
    }

    /**
     * complete task
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean completeTask(RemoteCompleteTask completeTask) {
        log.warn("服务调用异常 -> 降级处理");
        return false;
    }

    /**
     * complete task
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean completeTask(Long taskId, String message) {
        log.warn("服务调用异常 -> 降级处理");
        return false;
    }

    /**
     * start complete task
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean startCompleteTask(RemoteStartProcess startProcess) {
        log.warn("服务调用异常 -> 降级处理");
        return false;
    }

    /**
     * start by message event
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Long startByMessageEvent(StartMessageEventDTO request) {
        log.warn("服务调用异常 -> 降级处理");
        return null;
    }

    /**
     * trigger message event
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Long triggerMessageEvent(TriggerMessageEventDTO request) {
        log.warn("服务调用异常 -> 降级处理");
        return null;
    }

    /**
     * start by timer event
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Long startByTimerEvent(StartTimerEventDTO request) {
        log.warn("服务调用异常 -> 降级处理");
        return null;
    }

    /**
     * throw instance error event
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean throwInstanceErrorEvent(Long instanceId, String errorCode, String errorMessage) {
        log.warn("服务调用异常 -> 降级处理");
        return false;
    }

    /**
     * throw task error event
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean throwTaskErrorEvent(Long taskId, String errorCode, String errorMessage) {
        log.warn("服务调用异常 -> 降级处理");
        return false;
    }

}
