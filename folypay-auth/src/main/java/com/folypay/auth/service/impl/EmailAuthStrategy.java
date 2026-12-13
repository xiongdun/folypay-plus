package com.folypay.auth.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import com.folypay.auth.domain.vo.LoginVo;
import com.folypay.auth.form.EmailLoginBody;
import com.folypay.auth.service.IAuthStrategy;
import com.folypay.auth.service.SysLoginService;
import com.folypay.common.core.constant.Constants;
import com.folypay.common.core.constant.GlobalConstants;
import com.folypay.common.core.enums.LoginType;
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
 * 邮件认证策略
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@Service("email" + IAuthStrategy.BASE_NAME)
@RequiredArgsConstructor
public class EmailAuthStrategy implements IAuthStrategy {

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
        EmailLoginBody loginBody = JsonUtils.parseObject(body, EmailLoginBody.class);
        ValidatorUtils.validate(loginBody);
        String email = loginBody.getEmail();
        String emailCode = loginBody.getEmailCode();
        LoginUser loginUser = remoteUserService.getUserInfoByEmail(email);
        loginService.checkLogin(LoginType.EMAIL, loginUser.getUsername(), () -> !validateEmailCode(email, emailCode));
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
     * 校验邮箱验证码
     */
    private boolean validateEmailCode(String email, String emailCode) {
        String code = RedisUtils.getCacheObject(GlobalConstants.CAPTCHA_CODE_KEY + email);
        if (StringUtils.isBlank(code)) {
            loginService.recordLoginInfo(email, Constants.LOGIN_FAIL, MessageUtils.message("user.jcaptcha.expire"));
            throw new CaptchaExpireException();
        }
        return StringUtils.equals(code, emailCode);
    }

}
