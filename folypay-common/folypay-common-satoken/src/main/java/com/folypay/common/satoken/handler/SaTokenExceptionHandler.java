package com.folypay.common.satoken.handler;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.hutool.http.HttpStatus;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.utils.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * SaToken异常处理器
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@RestControllerAdvice
public class SaTokenExceptionHandler {

    @Value("${message.path:/resource/message}")
    private String messagePath = "/resource/message";

    /**
     * 处理权限码校验失败异常。
     *
     * @param e       异常信息
     * @param request 当前请求
     * @return 统一失败响应
     * @author xiongdun
     * @since 2026/12/12
     */
    @ExceptionHandler({NotPermissionException.class, NotRoleException.class})
    public R<Void> handleNotAccessException(RuntimeException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        String reason = e instanceof NotRoleException ? "角色权限校验失败" : "权限码校验失败";
        log.error("请求地址'{}',{}'{}'", requestURI, reason, e.getMessage());
        return R.fail(HttpStatus.HTTP_FORBIDDEN, "没有访问权限，请联系管理员授权");
    }

    /**
     * 处理未登录或登录态失效异常。
     *
     * @param e       异常信息
     * @param request 当前请求
     * @return 统一失败响应
     * @author xiongdun
     * @since 2026/12/12
     */
    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<?> handleNotLoginException(NotLoginException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.warn("请求地址'{}',认证失败,类型'{}'", requestURI, e.getType());
        if (StringUtils.equals(request.getServletPath(), messagePath)) {
            return ResponseEntity.status(HttpStatus.HTTP_UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(R.fail(HttpStatus.HTTP_UNAUTHORIZED, notLoginMessage(e)));
    }

    /**
     * 将 Sa-Token 未登录异常转换为可展示给用户的提示，禁止把原始异常消息（其中可能含 token）直接返回前端。
     */
    public static String notLoginMessage(NotLoginException e) {
        return switch (e.getType()) {
            case NotLoginException.TOKEN_TIMEOUT,
                 NotLoginException.TOKEN_FREEZE -> "登录已过期，请重新登录";
            case NotLoginException.BE_REPLACED -> "当前账号已在其他设备登录，您已被强制下线";
            case NotLoginException.KICK_OUT -> "账号已被管理员强制下线";
            default -> "登录状态异常，请重新登录";
        };
    }

}
