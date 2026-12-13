package com.folypay.common.core.exception;

import cn.hutool.core.text.StrFormatter;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serial;

/**
 * 业务异常（支持占位符 {} ）
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
public final class ServiceException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 错误码
     */
    private Integer code;

    /**
     * 错误提示
     */
    private String message;

    /**
     * 错误明细，内部调试错误
     */
    private String detailMessage;

    /**
     * service exception
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public ServiceException(String message) {
        this.message = message;
    }

    /**
     * service exception
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public ServiceException(String message, Integer code) {
        this.message = message;
        this.code = code;
    }

    /**
     * 使用错误消息和根因构造业务异常。
     *
     * @param message 错误消息
     * @param cause   根因
     * @author xiongdun
     * @since 2026/12/12
     */
    public ServiceException(String message, Throwable cause) {
        super(cause);
        this.message = message;
    }

    /**
     * service exception
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public ServiceException(String message, Object... args) {
        this.message = StrFormatter.format(message, args);
    }

    /**
     * get message
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String getMessage() {
        return message;
    }

    /**
     * set message
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public ServiceException setMessage(String message) {
        this.message = message;
        return this;
    }

    /**
     * set detail message
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public ServiceException setDetailMessage(String detailMessage) {
        this.detailMessage = detailMessage;
        return this;
    }
}
