package org.dromara.common.core.exception.user;

import java.io.Serial;

/**
 * 验证码失效异常类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public class CaptchaExpireException extends UserException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * captcha expire exception
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public CaptchaExpireException() {
        super("user.jcaptcha.expire");
    }
}
