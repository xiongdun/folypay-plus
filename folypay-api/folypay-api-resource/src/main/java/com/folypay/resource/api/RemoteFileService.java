package com.folypay.resource.api;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.resource.api.domain.RemoteFile;

import java.util.List;

/**
 * 文件服务
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface RemoteFileService {

    /**
     * 通过ossId查询对应的url
     *
     * @param ossIds ossId串逗号分隔
     * @return url串逗号分隔
     */
    String selectUrlByIds(String ossIds);

    /**
     * 通过ossId查询列表
     *
     * @param ossIds ossId串逗号分隔
     * @return 列表
     */
    List<RemoteFile> selectByIds(String ossIds);
}
