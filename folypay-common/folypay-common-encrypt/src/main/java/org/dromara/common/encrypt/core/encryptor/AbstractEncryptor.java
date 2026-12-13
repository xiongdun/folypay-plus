package org.dromara.common.encrypt.core.encryptor;

import org.dromara.common.encrypt.core.EncryptContext;
import org.dromara.common.encrypt.core.IEncryptor;

/**
 * 所有加密执行者的基类
 *
 * @author xiongdun
 * @version 4.6.0
 * @since 2026/12/12
 */
public abstract class AbstractEncryptor implements IEncryptor {

    /**
     * abstract encryptor
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public AbstractEncryptor(EncryptContext context) {
        // 用户配置校验与配置注入
    }

}
