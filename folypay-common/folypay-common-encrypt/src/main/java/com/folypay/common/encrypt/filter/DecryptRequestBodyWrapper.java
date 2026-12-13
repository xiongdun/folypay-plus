package com.folypay.common.encrypt.filter;

import cn.hutool.core.io.IoUtil;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import com.folypay.common.core.constant.Constants;
import com.folypay.common.encrypt.utils.EncryptUtils;
import org.springframework.http.MediaType;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * 解密请求参数工具类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public class DecryptRequestBodyWrapper extends HttpServletRequestWrapper {

    private final byte[] body;

    /**
     * 解密请求体并缓存为可重复读取的 JSON 请求体。
     *
     * @param request    原始请求
     * @param privateKey RSA 私钥
     * @param headerFlag 加密密钥请求头
     * @throws IOException 读取请求体异常
     * @author xiongdun
     * @since 2026/12/12
     */
    public DecryptRequestBodyWrapper(HttpServletRequest request, String privateKey, String headerFlag) throws IOException {
        super(request);
        // 获取 AES 密码 采用 RSA 加密
        String headerRsa = request.getHeader(headerFlag);
        String decryptAes = EncryptUtils.decryptByRsa(headerRsa, privateKey);
        // 解密 AES 密码
        String aesPassword = EncryptUtils.decryptByBase64(decryptAes);
        request.setCharacterEncoding(Constants.UTF8);
        byte[] readBytes = IoUtil.readBytes(request.getInputStream(), false);
        String requestBody = new String(readBytes, StandardCharsets.UTF_8);
        // 解密 body 采用 AES 加密
        String decryptBody = EncryptUtils.decryptByAes(requestBody, aesPassword);
        body = decryptBody.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * get reader
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public BufferedReader getReader() {
        Charset charset = Charset.forName(getCharacterEncoding());
        return new BufferedReader(new InputStreamReader(getInputStream(), charset));
    }


    /**
     * get content length
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public int getContentLength() {
        return body.length;
    }

    /**
     * get content length long
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public long getContentLengthLong() {
        return body.length;
    }

    /**
     * get content type
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String getContentType() {
        return MediaType.APPLICATION_JSON_VALUE;
    }


    /**
     * get input stream
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public ServletInputStream getInputStream() {
        final ByteArrayInputStream bais = new ByteArrayInputStream(body);
        return new ServletInputStream() {
            /**
             * read
             *
             * @author xiongdun
             * @since 2026/12/12
             */
            @Override
            public int read() {
                return bais.read();
            }

            /**
             * available
             *
             * @author xiongdun
             * @since 2026/12/12
             */
            @Override
            public int available() {
                return bais.available();
            }

            /**
             * is finished
             *
             * @author xiongdun
             * @since 2026/12/12
             */
            @Override
            public boolean isFinished() {
                return bais.available() == 0;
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
            public void setReadListener(ReadListener readListener) {

            }
        };
    }
}
