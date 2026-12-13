package org.dromara.gateway.filter.support;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.springframework.util.StreamUtils;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * 可重复读取请求体的包装类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public class CachedBodyHttpServletRequest extends HttpServletRequestWrapper {

    private final byte[] cachedBody;

    /**
     * cached body http servlet request
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public CachedBodyHttpServletRequest(HttpServletRequest request) throws IOException {
        super(request);
        this.cachedBody = StreamUtils.copyToByteArray(request.getInputStream());
    }

    /**
     * get input stream
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public ServletInputStream getInputStream() {
        ByteArrayInputStream inputStream = new ByteArrayInputStream(cachedBody);
        return new ServletInputStream() {
            /**
             * read
             *
             * @author xiongdun
             * @since 2026/12/12
             */
            @Override
            public int read() {
                return inputStream.read();
            }

            /**
             * is finished
             *
             * @author xiongdun
             * @since 2026/12/12
             */
            @Override
            public boolean isFinished() {
                return inputStream.available() == 0;
            }

            /**
             * is ready
             *
             * @author xiongdun
             * @since 2026/12/12
             */
            @Override
            public boolean isReady() {
                return true;
            }

            /**
             * set read listener
             *
             * @author xiongdun
             * @since 2026/12/12
             */
            @Override
            public void setReadListener(ReadListener listener) {
                // noop
            }
        };
    }

    /**
     * get reader
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public BufferedReader getReader() {
        Charset charset = getCharacterEncoding() == null
            ? StandardCharsets.UTF_8
            : Charset.forName(getCharacterEncoding());
        return new BufferedReader(new InputStreamReader(getInputStream(), charset));
    }

    /**
     * get cached body as string
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public String getCachedBodyAsString() {
        Charset charset = getCharacterEncoding() == null
            ? StandardCharsets.UTF_8
            : Charset.forName(getCharacterEncoding());
        return new String(cachedBody, charset);
    }
}
