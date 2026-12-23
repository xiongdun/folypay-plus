package com.folypay.auth.store;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.mall.api.RemoteStoreEmployeeService;
import com.folypay.mall.api.domain.store.RemoteStoreAccessVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeLoginBo;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/** 门店双阶段认证：mall 验证员工，auth 独立管理临时上下文和令牌。 */
@Service
public class StoreAuthService {
    static final Duration CONTEXT_TTL = Duration.ofMinutes(5);

    @DubboReference
    private RemoteStoreEmployeeService remoteStoreEmployeeService;
    private final StoreLoginContextStore contextStore;
    private final StoreTokenIssuer tokenIssuer;

    public StoreAuthService(StoreLoginContextStore contextStore, StoreTokenIssuer tokenIssuer) {
        this.contextStore = contextStore;
        this.tokenIssuer = tokenIssuer;
    }

    /** 第一阶段仅返回短期上下文，绝不提前签发可操作订单的令牌。 */
    public StoreAuthModels.LoginResponse login(StoreAuthModels.LoginRequest request) {
        if (request == null || StringUtils.isBlank(request.getUsername()) || StringUtils.isBlank(request.getPassword())
            || StringUtils.isBlank(request.getClientId())) {
            throw new ServiceException("员工账号、密码和客户端不能为空");
        }
        RemoteStoreEmployeeLoginBo login = new RemoteStoreEmployeeLoginBo();
        login.setUsername(request.getUsername());
        login.setPassword(request.getPassword());
        RemoteStoreEmployeeAuthVo authentication;
        try {
            authentication = remoteStoreEmployeeService.authenticate(login);
        } catch (RuntimeException exception) {
            throw new ServiceException("门店员工凭证无效或没有可用门店");
        }
        if (authentication == null || authentication.getEmployeeId() == null
            || authentication.getStores() == null || authentication.getStores().isEmpty()) {
            throw new ServiceException("门店员工凭证无效或没有可用门店");
        }
        String rawContext = IdUtil.fastSimpleUUID() + IdUtil.fastSimpleUUID();
        StoreLoginContext context = new StoreLoginContext();
        context.setAuthentication(authentication);
        context.setExpireAt(LocalDateTime.now().plus(CONTEXT_TTL));
        contextStore.save(DigestUtil.sha256Hex(rawContext), context, CONTEXT_TTL);
        remoteStoreEmployeeService.recordAuthAudit(authentication.getEmployeeId(), null,
            "STORE_LOGIN", "temporary context issued");

        StoreAuthModels.LoginResponse response = new StoreAuthModels.LoginResponse();
        response.setLoginContext(rawContext);
        response.setExpiresIn(CONTEXT_TTL.toSeconds());
        response.setEmployeeId(authentication.getEmployeeId());
        response.setEmployeeName(authentication.getEmployeeName());
        response.setStores(authentication.getStores());
        response.setSelectionRequired(authentication.getStores().size() != 1);
        return response;
    }

    /** 选店时重新验证门店启用状态，并原子消费临时上下文。 */
    public StoreAuthModels.StoreSessionResponse selectStore(StoreAuthModels.SelectStoreRequest request) {
        if (request == null || StringUtils.isBlank(request.getLoginContext()) || request.getStoreId() == null
            || StringUtils.isBlank(request.getClientId())) {
            throw new ServiceException("临时上下文、门店和客户端不能为空");
        }
        StoreLoginContext context = contextStore.consume(DigestUtil.sha256Hex(request.getLoginContext()));
        if (context == null || context.getExpireAt() == null || !context.getExpireAt().isAfter(LocalDateTime.now())) {
            throw new ServiceException("门店登录上下文已过期，请重新登录");
        }
        RemoteStoreEmployeeAuthVo authentication = context.getAuthentication();
        List<Long> allowed = authentication.getStores().stream()
            .map(RemoteStoreEmployeeAuthVo.StoreOption::getStoreId).toList();
        if (!allowed.contains(request.getStoreId())) {
            throw new ServiceException("员工不属于所选门店");
        }
        RemoteStoreAccessVo access = remoteStoreEmployeeService.validateStoreAccess(
            authentication.getEmployeeId(), request.getStoreId());
        if (access == null || !access.isAllowed()) {
            throw new ServiceException("门店已停用或员工访问权限已撤销");
        }
        StoreAuthModels.StoreSessionResponse issued = tokenIssuer.issue(access, request.getClientId());
        remoteStoreEmployeeService.recordAuthAudit(access.getEmployeeId(), access.getStoreId(),
            "STORE_SELECT", "client=" + (request.getClientId() == null ? "" : request.getClientId()));
        return issued;
    }
}
