package com.folypay.credit.admin.service;

import cn.dev33.satoken.stp.StpUtil;
import org.springframework.stereotype.Service;

/**
 * 管理服务层权限判断，用于在无字段权限时禁止敏感字段检索，而不仅仅依赖页面隐藏。
 */
@Service
public class CreditAdminPermissionService {

    /**
     * 当前登录用户是否拥有任一权限；无登录上下文返回 false。
     */
    public boolean hasAny(String... permissions) {
        try {
            for (String permission : permissions) {
                if (StpUtil.hasPermission(permission)) {
                    return true;
                }
            }
        } catch (RuntimeException ignored) {
            return false;
        }
        return false;
    }
}
