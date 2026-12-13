package org.dromara.common.core.exception;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serial;

/**
 * sse 特制异常
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
public final class SseException extends RuntimeException {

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
     * sse exception
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public SseException(String message) {
        this.message = message;
    }

    /**
     * sse exception
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public SseException(String message, Integer code) {
        this.message = message;
        this.code = code;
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
    public SseException setMessage(String message) {
        this.message = message;
        return this;
    }

    /**
     * set detail message
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public SseException setDetailMessage(String detailMessage) {
        this.detailMessage = detailMessage;
        return this;
    }
}
