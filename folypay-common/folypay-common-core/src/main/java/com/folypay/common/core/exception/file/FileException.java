package com.folypay.common.core.exception.file;

import com.folypay.common.core.exception.base.BaseException;

import java.io.Serial;

/**
 * 文件信息异常类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public class FileException extends BaseException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * file exception
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public FileException(String code, Object[] args) {
        super("file", code, args, null);
    }

}
