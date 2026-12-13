package com.folypay.common.core.xss;

import cn.hutool.core.util.ReUtil;
import cn.hutool.http.HtmlUtil;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import com.folypay.common.core.utils.StringUtils;

/**
 * 自定义xss校验注解实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public class XssValidator implements ConstraintValidator<Xss, String> {

    /**
     * is valid
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean isValid(String value, ConstraintValidatorContext constraintValidatorContext) {
        if (StringUtils.isBlank(value)) {
            return true;
        }
        return !ReUtil.contains(HtmlUtil.RE_HTML_MARK, value);
    }

}
