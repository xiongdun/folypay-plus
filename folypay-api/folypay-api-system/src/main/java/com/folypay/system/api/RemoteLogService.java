package com.folypay.system.api;

import com.folypay.system.api.domain.bo.RemoteLoginInfoBo;
import com.folypay.system.api.domain.bo.RemoteOperLogBo;

/**
 * 日志服务
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface RemoteLogService {

    /**
     * 保存系统日志
     *
     * @param sysOperLog 日志实体
     */
    void saveLog(RemoteOperLogBo sysOperLog);

    /**
     * 保存访问记录
     *
     * @param sysLoginInfo 访问实体
     */
    void saveLoginInfo(RemoteLoginInfoBo sysLoginInfo);

}
