package com.folypay.common.core.exception.user;

import java.io.Serial;

/**
 * 验证码错误异常类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public class CaptchaException extends UserException {
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * captcha exception
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public CaptchaException() {
        super("user.jcaptcha.error");
    }

    /**
     * captcha exception
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public CaptchaException(String msg) {
        super(msg);
    }
}
