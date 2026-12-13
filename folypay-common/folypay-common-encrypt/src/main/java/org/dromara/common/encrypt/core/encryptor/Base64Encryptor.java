package org.dromara.common.encrypt.core.encryptor;

import org.dromara.common.encrypt.core.EncryptContext;
import org.dromara.common.encrypt.enums.AlgorithmType;
import org.dromara.common.encrypt.enums.EncodeType;
import org.dromara.common.encrypt.utils.EncryptUtils;

/**
 * Base64算法实现
 *
 * @author xiongdun
 * @version 4.6.0
 * @since 2026/12/12
 */
public class Base64Encryptor extends AbstractEncryptor {

    /**
     * base64 encryptor
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public Base64Encryptor(EncryptContext context) {
        super(context);
    }

    /**
     * 获得当前算法
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public AlgorithmType algorithm() {
        return AlgorithmType.BASE64;
    }

    /**
     * 加密
     *
     * @param value      待加密字符串
     * @param encodeType 加密后的编码格式
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String encrypt(String value, EncodeType encodeType) {
        return EncryptUtils.encryptByBase64(value);
    }

    /**
     * 解密
     *
     * @param value 待加密字符串
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String decrypt(String value) {
        return EncryptUtils.decryptByBase64(value);
    }
}
