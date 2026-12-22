package com.folypay.credit.service.impl;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 验证授信服务启动时不存在 Spring Bean 循环依赖。
 */
class CreditServiceDependencyWiringTest {

    private static final Class<?>[] REAL_BEANS = {
        CreditApplyServiceImpl.class,
        VersionedCreditGrantServiceImpl.class,
        CreditIntakeServiceImpl.class,
        CreditRiskDecisionService.class
    };

    @Test
    void contextCanCreateCreditServiceBeansWithoutCircularDependency() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            Set<Class<?>> registeredMocks = new HashSet<>();
            for (Class<?> beanType : REAL_BEANS) {
                for (Class<?> dependencyType : beanType.getDeclaredConstructors()[0].getParameterTypes()) {
                    if (ObjectProvider.class.isAssignableFrom(dependencyType)
                        || isProvidedByRealBean(dependencyType)
                        || !registeredMocks.add(dependencyType)) {
                        continue;
                    }
                    context.getBeanFactory().registerSingleton(
                        "mock:" + dependencyType.getName(), Mockito.mock(dependencyType));
                }
            }
            for (Class<?> beanType : REAL_BEANS) {
                context.register(beanType);
            }

            context.refresh();

            assertNotNull(context.getBean(CreditApplyServiceImpl.class));
            assertNotNull(context.getBean(VersionedCreditGrantServiceImpl.class));
            assertNotNull(context.getBean(CreditIntakeServiceImpl.class));
            assertNotNull(context.getBean(CreditRiskDecisionService.class));
        }
    }

    private static boolean isProvidedByRealBean(Class<?> dependencyType) {
        for (Class<?> beanType : REAL_BEANS) {
            if (dependencyType.isAssignableFrom(beanType)) {
                return true;
            }
        }
        return false;
    }
}
