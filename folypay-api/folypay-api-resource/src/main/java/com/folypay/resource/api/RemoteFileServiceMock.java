package com.folypay.resource.api;

import lombok.extern.slf4j.Slf4j;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.resource.api.domain.RemoteFile;

import java.util.List;

/**
 * 文件服务(降级处理)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
public class RemoteFileServiceMock implements RemoteFileService {

    /**
     * 通过ossId查询对应的url
     *
     * @param ossIds ossId串逗号分隔
     * @return url串逗号分隔
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String selectUrlByIds(String ossIds) {
        log.warn("服务调用异常 -> 降级处理");
        return StringUtils.EMPTY;
    }

    /**
     * 通过ossId查询列表
     *
     * @param ossIds ossId串逗号分隔
     * @return 列表
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<RemoteFile> selectByIds(String ossIds) {
        log.warn("服务调用异常 -> 降级处理");
        return List.of();
    }

}
