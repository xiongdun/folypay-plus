package com.folypay.mall.integration.foal.client;

import java.net.URI;
import java.util.Map;

/** 可替换的 FOAL HTTP 传输层，离线测试只使用合成响应。 */
public interface FoalTransport {

    Response execute(URI uri, String method, Map<String, String> headers, String body,
                     java.time.Duration readTimeout);

    record Response(int statusCode, String body) {
    }

    /** 不携带地址或报文的传输异常。 */
    class TransportException extends RuntimeException {
        private final boolean timeout;

        public TransportException(String message, boolean timeout, Throwable cause) {
            super(message, cause);
            this.timeout = timeout;
        }

        public boolean isTimeout() {
            return timeout;
        }
    }
}
