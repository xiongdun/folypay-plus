package org.dromara.common.mybatis.aspect;

import org.aopalliance.aop.Advice;
import org.springframework.aop.Pointcut;
import org.springframework.aop.support.AbstractPointcutAdvisor;

/**
 * 数据权限注解切面定义
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@SuppressWarnings("all")
public class DataPermissionPointcutAdvisor extends AbstractPointcutAdvisor {

    private final Advice advice;
    private final Pointcut pointcut;

    /**
     * data permission pointcut advisor
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public DataPermissionPointcutAdvisor() {
        this.advice = new DataPermissionAdvice();
        this.pointcut = new DataPermissionPointcut();
    }

    /**
     * get pointcut
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Pointcut getPointcut() {
        return this.pointcut;
    }

    /**
     * get advice
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Advice getAdvice() {
        return this.advice;
    }

}
