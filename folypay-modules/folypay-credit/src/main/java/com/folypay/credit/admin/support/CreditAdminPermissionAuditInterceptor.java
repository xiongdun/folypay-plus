package com.folypay.credit.admin.support;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import com.folypay.credit.admin.service.CreditAdminAccessLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 记录管理端被 Sa-Token 拒绝的匿名/越权请求。拦截器位于权限拦截器之前以便收到其异常。
 */
@Slf4j
@RequiredArgsConstructor
public class CreditAdminPermissionAuditInterceptor implements HandlerInterceptor {

    private final CreditAdminAccessLogService accessLogService;

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        if (!isPermissionFailure(ex)) {
            return;
        }
        try {
            String action = ex instanceof NotLoginException ? "ANONYMOUS_DENIED" : "PERMISSION_DENIED";
            String reason = ex.getClass().getSimpleName() + ":" + ex.getMessage();
            accessLogService.record(CreditAdminActor.current(), action, "ADMIN_API",
                request.getRequestURI(), false, reason, null);
        } catch (RuntimeException logException) {
            log.error("记录管理端越权审计失败,path={}", request.getRequestURI(), logException);
        }
    }

    private boolean isPermissionFailure(Throwable error) {
        Throwable current = error;
        int depth = 0;
        while (current != null && depth++ < 8) {
            if (current instanceof NotPermissionException
                || current instanceof NotRoleException
                || current instanceof NotLoginException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
