package com.folypay.system.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.system.api.RemoteLogService;
import com.folypay.system.api.domain.bo.RemoteLoginInfoBo;
import com.folypay.system.api.domain.bo.RemoteOperLogBo;
import com.folypay.system.domain.bo.SysLoginInfoBo;
import com.folypay.system.domain.bo.SysOperLogBo;
import com.folypay.system.service.ISysLoginInfoService;
import com.folypay.system.service.ISysOperLogService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * 操作日志记录
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
@DubboService
public class RemoteLogServiceImpl implements RemoteLogService {

    private final ISysOperLogService operLogService;
    private final ISysLoginInfoService loginInfoService;

    /**
     * 保存系统日志
     *
     * @param remoteOperLogBo 日志实体
     * @author xiongdun
     * @since 2026/12/12
     */
    @Async
    @Override
    public void saveLog(RemoteOperLogBo remoteOperLogBo) {
        SysOperLogBo sysOperLogBo = MapstructUtils.convert(remoteOperLogBo, SysOperLogBo.class);
        operLogService.insertOperlog(sysOperLogBo);
    }

    /**
     * 保存访问记录
     *
     * @param remoteLoginInfoBo 访问实体
     * @author xiongdun
     * @since 2026/12/12
     */
    @Async
    @Override
    public void saveLoginInfo(RemoteLoginInfoBo remoteLoginInfoBo) {
        SysLoginInfoBo sysLoginInfoBo = MapstructUtils.convert(remoteLoginInfoBo, SysLoginInfoBo.class);
        loginInfoService.insertLoginInfo(sysLoginInfoBo);
    }
}
