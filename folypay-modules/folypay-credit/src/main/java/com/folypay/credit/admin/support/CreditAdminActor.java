package com.folypay.credit.admin.support;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.satoken.utils.LoginHelper;

/**
 * 管理端操作者提取。Denied/匿名访问统一记录为 anonymous，避免把空操作者写成可伪造角色。
 */
public final class CreditAdminActor {

    private CreditAdminActor() {
    }

    /**
     * 当前登录账号；无登录上下文（离线单元调用）时返回 anonymous。
     */
    public static String current() {
        try {
            String username = LoginHelper.getUsername();
            return StringUtils.isBlank(username) ? "anonymous" : username;
        } catch (RuntimeException exception) {
            return "anonymous";
        }
    }
}
