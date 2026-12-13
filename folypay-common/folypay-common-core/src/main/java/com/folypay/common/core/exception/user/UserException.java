package com.folypay.common.core.exception.user;

import com.folypay.common.core.exception.base.BaseException;

import java.io.Serial;

/**
 * 用户信息异常类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public class UserException extends BaseException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * user exception
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public UserException(String code, Object... args) {
        super("user", code, args, null);
    }
}
