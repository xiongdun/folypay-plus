package com.folypay.auth.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import com.folypay.common.core.constant.RegexConstants;

/**
 * 客户绑定或换绑手机号请求对象
 */
@Data
public class PhoneBindBody {

    @NotBlank(message = "{user.phonenumber.not.blank}")
    @Pattern(regexp = RegexConstants.PHONE_NUMBER, message = "手机号格式不正确")
    private String phoneNumber;

    @NotBlank(message = "{sms.code.not.blank}")
    private String smsCode;

}
