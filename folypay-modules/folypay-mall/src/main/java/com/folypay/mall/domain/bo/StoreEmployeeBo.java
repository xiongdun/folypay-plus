package com.folypay.mall.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/** 后台维护门店员工及门店授权的表单。 */
@Data
public class StoreEmployeeBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private Long employeeId;
    @NotBlank(message = "登录账号不能为空")
    @Size(max = 64, message = "登录账号不能超过64个字符")
    private String username;
    @Size(max = 72, message = "密码不能超过72个字符")
    private String password;
    @NotBlank(message = "员工姓名不能为空")
    @Size(max = 100, message = "员工姓名不能超过100个字符")
    private String employeeName;
    @NotBlank(message = "员工状态不能为空")
    private String status;
    @NotEmpty(message = "至少授权一个门店")
    private List<@NotNull(message = "门店不能为空") Long> storeIds;
    private List<String> permissions;
}
