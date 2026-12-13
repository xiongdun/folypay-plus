package com.folypay.common.encrypt.core.encryptor;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.core.EncryptContext;
import com.folypay.common.encrypt.enums.AlgorithmType;
import com.folypay.common.encrypt.enums.EncodeType;
import com.folypay.common.encrypt.utils.EncryptUtils;


/**
 * RSA算法实现
 *
 * @author xiongdun
 * @version 4.6.0
 * @since 2026/12/12
 */
public class RsaEncryptor extends AbstractEncryptor {

    private final EncryptContext context;

    /**
     * rsa encryptor
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public RsaEncryptor(EncryptContext context) {
        super(context);
        String privateKey = context.getPrivateKey();
        String publicKey = context.getPublicKey();
        if (StringUtils.isAnyEmpty(privateKey, publicKey)) {
            throw new IllegalArgumentException("RSA公私钥均需要提供，公钥加密，私钥解密。");
        }
        this.context = context;
    }

    /**
     * 获得当前算法
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public AlgorithmType algorithm() {
        return AlgorithmType.RSA;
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
        if (encodeType == EncodeType.HEX) {
            return EncryptUtils.encryptByRsaHex(value, context.getPublicKey());
        } else {
            return EncryptUtils.encryptByRsa(value, context.getPublicKey());
        }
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
        return EncryptUtils.decryptByRsa(value, context.getPrivateKey());
    }
}
