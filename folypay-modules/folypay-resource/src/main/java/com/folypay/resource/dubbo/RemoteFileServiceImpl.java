package com.folypay.resource.dubbo;

import cn.hutool.core.convert.Convert;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboService;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.json.utils.JsonUtils;
import com.folypay.common.oss.client.OssClient;
import com.folypay.common.oss.factory.OssFactory;
import com.folypay.common.oss.model.PutObjectResult;
import com.folypay.resource.api.RemoteFileService;
import com.folypay.resource.api.domain.RemoteFile;
import com.folypay.resource.domain.SysOssExt;
import com.folypay.resource.domain.bo.SysOssBo;
import com.folypay.resource.domain.vo.SysOssVo;
import com.folypay.resource.service.ISysOssService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 文件请求处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@Service
@RequiredArgsConstructor
@DubboService
public class RemoteFileServiceImpl implements RemoteFileService {

    private final ISysOssService sysOssService;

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
        return sysOssService.selectUrlByIds(ossIds);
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
        List<SysOssVo> sysOssVos = sysOssService.selectVoByIds(StringUtils.splitTo(ossIds, Convert::toLong));
        return MapstructUtils.convert(sysOssVos, RemoteFile.class);
    }
}
