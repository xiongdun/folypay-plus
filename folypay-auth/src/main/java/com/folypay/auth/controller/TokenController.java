package com.folypay.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.ObjectUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.zhyd.oauth.model.AuthResponse;
import me.zhyd.oauth.model.AuthUser;
import me.zhyd.oauth.request.AuthRequest;
import me.zhyd.oauth.utils.AuthStateUtils;
import org.apache.dubbo.config.annotation.DubboReference;
import com.folypay.auth.domain.vo.LoginVo;
import com.folypay.auth.form.PhoneBindBody;
import com.folypay.auth.form.RegisterBody;
import com.folypay.auth.form.SocialLoginBody;
import com.folypay.auth.service.IAuthStrategy;
import com.folypay.auth.service.SysLoginService;
import com.folypay.common.core.constant.SystemConstants;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.domain.model.LoginBody;
import com.folypay.common.core.utils.DateUtils;
import com.folypay.common.core.utils.MessageUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.core.utils.ValidatorUtils;
import com.folypay.common.encrypt.annotation.ApiEncrypt;
import com.folypay.common.json.utils.JsonUtils;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.common.social.config.properties.SocialLoginConfigProperties;
import com.folypay.common.social.config.properties.SocialProperties;
import com.folypay.common.social.utils.SocialUtils;
import com.folypay.resource.api.RemoteMessageService;
import com.folypay.system.api.RemoteClientService;
import com.folypay.system.api.RemoteConfigService;
import com.folypay.system.api.RemoteSocialService;
import com.folypay.system.api.domain.vo.RemoteClientVo;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * token 控制
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@RequiredArgsConstructor
@RestController
public class TokenController {

    private final SocialProperties socialProperties;
    private final SysLoginService sysLoginService;
    private final ScheduledExecutorService scheduledExecutorService;

    @DubboReference
    private final RemoteConfigService remoteConfigService;
    @DubboReference
    private final RemoteClientService remoteClientService;
    @DubboReference
    private final RemoteSocialService remoteSocialService;
    @DubboReference(stub = "true")
    private final RemoteMessageService remoteMessageService;

    /**
     * 登录方法
     *
     * @param body 登录信息
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @ApiEncrypt
    @PostMapping("/login")
    public R<LoginVo> login(@RequestBody String body) {
        LoginBody loginBody = JsonUtils.parseObject(body, LoginBody.class);
        ValidatorUtils.validate(loginBody);
        // 授权类型和客户端id
        String clientId = loginBody.getClientId();
        String grantType = loginBody.getGrantType();
        RemoteClientVo clientVo = remoteClientService.queryByClientId(clientId);

        // 查询不到 client 或 client 内不包含 grantType
        if (ObjectUtil.isNull(clientVo) || !StringUtils.contains(clientVo.getGrantType(), grantType)) {
            log.info("客户端id: {} 认证类型：{} 异常!.", clientId, grantType);
            return R.fail(MessageUtils.message("auth.grant.type.error"));
        } else if (StringUtils.notEquals(SystemConstants.NORMAL, clientVo.getStatus())) {
            return R.fail(MessageUtils.message("auth.grant.type.blocked"));
        }
        // 登录
        LoginVo loginVo = IAuthStrategy.login(body, clientVo, grantType);

        Long userId = LoginHelper.getUserId();
        scheduledExecutorService.schedule(() -> {
            remoteMessageService.publishMessage(List.of(userId), DateUtils.getTodayHour(new Date()) + "好，欢迎登录 folypay-plus 后台管理系统");
        }, 5, TimeUnit.SECONDS);
        return R.ok(loginVo);
    }

    /**
     * 第三方登录请求
     *
     * @param source 登录来源
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @GetMapping("/binding/{source}")
    public R<String> authBinding(@PathVariable("source") String source) {
        SocialLoginConfigProperties obj = socialProperties.getType().get(source);
        if (ObjectUtil.isNull(obj)) {
            return R.fail(source + "平台账号暂不支持");
        }
        AuthRequest authRequest = SocialUtils.getAuthRequest(source, socialProperties);
        String authorizeUrl = authRequest.authorize(AuthStateUtils.createState());
        return R.data(authorizeUrl);
    }

    /**
     * 第三方登录回调业务处理 绑定授权
     *
     * @param loginBody 请求体
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @PostMapping("/social/callback")
    public R<Void> socialCallback(@RequestBody SocialLoginBody loginBody) {
        // 获取第三方登录信息
        AuthResponse<AuthUser> response = SocialUtils.loginAuth(
            loginBody.getSource(), loginBody.getSocialCode(),
            loginBody.getSocialState(), socialProperties);
        AuthUser authUserData = response.getData();
        // 判断授权响应是否成功
        if (!response.ok()) {
            return R.fail(response.getMsg());
        }
        sysLoginService.socialRegister(authUserData);
        return R.ok();
    }


    /**
     * 取消授权
     *
     * @param socialId socialId
     * @author xiongdun
     * @since 2026/12/12
     */
    @DeleteMapping(value = "/unlock/{socialId}")
    public R<Void> unlockSocial(@PathVariable Long socialId) {
        Boolean rows = remoteSocialService.deleteWithValidById(socialId);
        return rows ? R.ok() : R.fail("取消授权失败");
    }

    /**
     * 登出方法
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @PostMapping("/logout")
    public R<Void> logout() {
        sysLoginService.logout();
        return R.ok();
    }

    /**
     * 用户注册
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @ApiEncrypt
    @PostMapping("/register")
    public R<Void> register(@RequestBody RegisterBody registerBody) {
        if (!remoteConfigService.selectRegisterEnabled()) {
            return R.fail("当前系统没有开启注册功能！");
        }
        ValidatorUtils.validate(registerBody);
        // 用户注册
        sysLoginService.register(registerBody);
        return R.ok();
    }

    /**
     * 当前账号手机号绑定状态（脱敏展示）
     */
    @SaCheckLogin
    @GetMapping("/phone")
    public R<PhoneBindingVo> phoneStatus() {
        String phone = sysLoginService.selectBoundPhone(LoginHelper.getUserId());
        boolean bound = StringUtils.isNotBlank(phone);
        return R.ok(new PhoneBindingVo(bound, bound ? maskPhone(phone) : ""));
    }

    /**
     * 绑定或换绑当前账号手机号
     */
    @SaCheckLogin
    @ApiEncrypt
    @PostMapping("/phone/bind")
    public R<Void> bindPhone(@Validated @RequestBody PhoneBindBody body) {
        sysLoginService.bindPhone(LoginHelper.getUserId(), body.getPhoneNumber(), body.getSmsCode());
        return R.ok();
    }

    private static String maskPhone(String phone) {
        String trimmed = phone.trim();
        if (trimmed.length() <= 4) {
            return "****";
        }
        return "****" + trimmed.substring(trimmed.length() - 4);
    }

    public record PhoneBindingVo(boolean bound, String maskedPhone) {
    }

}
