package com.folypay.system.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.system.api.RemoteClientService;
import com.folypay.system.api.domain.vo.RemoteClientVo;
import com.folypay.system.domain.vo.SysClientVo;
import com.folypay.system.service.ISysClientService;
import org.springframework.stereotype.Service;

/**
 * 客户端服务
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
@DubboService
public class RemoteClientServiceImpl implements RemoteClientService {

    private final ISysClientService sysClientService;

    /**
     * 根据客户端id获取客户端详情
     *
     * @see com.folypay.system.domain.convert.SysClientVoConvert
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RemoteClientVo queryByClientId(String clientId) {
        SysClientVo vo = sysClientService.queryByClientId(clientId);
        return MapstructUtils.convert(vo, RemoteClientVo.class);
    }

}
