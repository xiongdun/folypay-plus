package com.folypay.credit.liteflow;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import com.folypay.credit.domain.FlowNodeLog;
import com.folypay.credit.mapper.FlowNodeLogMapper;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.time.LocalDateTime;

/**
 * LiteFlow 节点执行留痕切面
 * 在每个审批节点执行前后自动记录 flow_node_log(节点/单据/耗时/结果/失败原因), 实现可审计
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class FlowNodeLogAspect {

    private final FlowNodeLogMapper flowNodeLogMapper;

    /**
     * 拦截所有 LiteFlow 节点的 process 执行, 记录节点执行日志
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Around("execution(* com.yomahub.liteflow.core.NodeComponent.process())")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        Object target = pjp.getTarget();
        FlowNodeLog nodeLog = new FlowNodeLog();
        nodeLog.setNodeId(resolveNodeId(target));
        nodeLog.setNodeName(target.getClass().getSimpleName());
        nodeLog.setStartTime(LocalDateTime.now());
        long start = System.currentTimeMillis();
        fillBizInfo(target, nodeLog);
        Throwable failure = null;
        try {
            Object result = pjp.proceed();
            nodeLog.setNodeStatus("SUCCESS");
            return result;
        } catch (Throwable t) {
            failure = t;
            nodeLog.setNodeStatus("FAIL");
            nodeLog.setErrorMsg(t.getMessage());
            throw t;
        } finally {
            nodeLog.setCostTime(System.currentTimeMillis() - start);
            nodeLog.setEndTime(LocalDateTime.now());
            try {
                flowNodeLogMapper.insert(nodeLog);
            } catch (Exception e) {
                if (failure != null) {
                    failure.addSuppressed(e);
                } else {
                    throw e;
                }
            }
        }
    }

    /**
     * 从 @LiteflowComponent 注解解析节点ID
     */
    private String resolveNodeId(Object target) {
        LiteflowComponent annotation = target.getClass().getAnnotation(LiteflowComponent.class);
        return annotation != null ? annotation.value() : target.getClass().getSimpleName();
    }

    /**
     * 通过反射调用 getContextBean 填充业务单据信息(业务类型/单据ID/单据号)
     */
    private void fillBizInfo(Object target, FlowNodeLog nodeLog) {
        try {
            Method method = NodeComponent.class.getDeclaredMethod("getContextBean", Class.class);
            method.setAccessible(true);
            Object context = method.invoke(target, CreditFlowContext.class);
            if (context instanceof CreditFlowContext creditContext) {
                nodeLog.setBizType(creditContext.getBizType());
                nodeLog.setBizId(creditContext.getBizId());
                nodeLog.setBizNo(creditContext.getBizNo());
                nodeLog.setChainCode(resolveChain(creditContext.getBizType()));
            }
        } catch (Exception e) {
            log.debug("获取流程上下文失败: {}", e.getMessage());
        }
    }

    /**
     * 按业务类型推断所属流程链
     */
    private String resolveChain(String bizType) {
        if (bizType == null) {
            return null;
        }
        return switch (bizType) {
            case "CREDIT" -> "credit_audit_chain";
            case "LOAN" -> "loan_audit_chain";
            case "DISBURSE" -> "disburse_chain";
            case "REPAY_DEDUCT" -> "repay_deduct_chain";
            case "REPAY" -> "repay_chain";
            case "POSTLOAN_OVERDUE" -> "postloan_overdue_chain";
            case "POSTLOAN" -> "postloan_collection_chain";
            default -> null;
        };
    }

}
