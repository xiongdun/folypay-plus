package com.folypay.auth.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.crypto.digest.BCrypt;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import com.folypay.auth.domain.vo.LoginVo;
import com.folypay.auth.form.PasswordLoginBody;
import com.folypay.auth.properties.CaptchaProperties;
import com.folypay.auth.service.IAuthStrategy;
import com.folypay.auth.service.SysLoginService;
import com.folypay.common.core.constant.Constants;
import com.folypay.common.core.constant.GlobalConstants;
import com.folypay.common.core.enums.LoginType;
import com.folypay.common.core.exception.user.CaptchaException;
import com.folypay.common.core.exception.user.CaptchaExpireException;
import com.folypay.common.core.utils.MessageUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.core.utils.ValidatorUtils;
import com.folypay.common.json.utils.JsonUtils;
import com.folypay.common.redis.utils.RedisUtils;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.system.api.RemoteUserService;
import com.folypay.system.api.domain.vo.RemoteClientVo;
import com.folypay.system.api.model.LoginUser;
import org.springframework.stereotype.Service;

/**
 * 密码认证策略
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@Service("password" + IAuthStrategy.BASE_NAME)
@RequiredArgsConstructor
public class PasswordAuthStrategy implements IAuthStrategy {

    private final CaptchaProperties captchaProperties;

    private final SysLoginService loginService;

    @DubboReference
    private RemoteUserService remoteUserService;

    /**
     * login
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public LoginVo login(String body, RemoteClientVo client) {
        PasswordLoginBody loginBody = JsonUtils.parseObject(body, PasswordLoginBody.class);
        ValidatorUtils.validate(loginBody);
        String username = loginBody.getUsername();
        String password = loginBody.getPassword();
        String code = loginBody.getCode();
        String uuid = loginBody.getUuid();

        // 验证码开关
        if (captchaProperties.getEnabled()) {
            validateCaptcha(username, code, uuid);
        }
        LoginUser loginUser = remoteUserService.getUserInfo(username);
        loginService.checkLogin(LoginType.PASSWORD, username, () -> !BCrypt.checkpw(password, loginUser.getPassword()));
        loginUser.setClientKey(client.getClientKey());
        loginUser.setDeviceType(client.getDeviceType());
        SaLoginParameter model = IAuthStrategy.buildLoginParameter(client);
        // 生成token
        LoginHelper.login(loginUser, model);

        LoginVo loginVo = new LoginVo();
        loginVo.setAccessToken(StpUtil.getTokenValue());
        loginVo.setExpireIn(StpUtil.getTokenTimeout());
        loginVo.setClientId(client.getClientId());
        return loginVo;
    }

    /**
     * 校验验证码
     *
     * @param username 用户名
     * @param code     验证码
     * @param uuid     唯一标识
     */
    private void validateCaptcha(String username, String code, String uuid) {
        String verifyKey = GlobalConstants.CAPTCHA_CODE_KEY + StringUtils.blankToDefault(uuid, "");
        String captcha = RedisUtils.getCacheObject(verifyKey);
        RedisUtils.deleteObject(verifyKey);
        if (captcha == null) {
            loginService.recordLoginInfo(username, Constants.LOGIN_FAIL, MessageUtils.message("user.jcaptcha.expire"));
            throw new CaptchaExpireException();
        }
        if (!StringUtils.equalsIgnoreCase(code, captcha)) {
            loginService.recordLoginInfo(username, Constants.LOGIN_FAIL, MessageUtils.message("user.jcaptcha.error"));
            throw new CaptchaException();
        }
    }

}
