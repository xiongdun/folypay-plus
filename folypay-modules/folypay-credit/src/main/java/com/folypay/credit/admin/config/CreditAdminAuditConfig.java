package com.folypay.credit.admin.config;

import com.folypay.credit.admin.service.CreditAdminAccessLogService;
import com.folypay.credit.admin.support.CreditAdminPermissionAuditInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 管理端权限拒绝审计拦截器注册。
 */
@Configuration
@RequiredArgsConstructor
public class CreditAdminAuditConfig implements WebMvcConfigurer {

    private final CreditAdminAccessLogService accessLogService;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new CreditAdminPermissionAuditInterceptor(accessLogService))
            .addPathPatterns("/admin/**")
            .order(Ordered.HIGHEST_PRECEDENCE);
    }
}
