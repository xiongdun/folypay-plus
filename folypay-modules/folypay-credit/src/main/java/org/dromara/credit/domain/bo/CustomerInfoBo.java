package org.dromara.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.dromara.credit.domain.CustomerInfo;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 自然人客户主档业务对象 customer_info
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CustomerInfo.class, reverseConvertGenerate = false)
public class CustomerInfoBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 自然人客户ID
     */
    private Long customerId;

    /**
     * 证件类型
     */
    @NotBlank(message = "证件类型不能为空")
    private String documentType;

    /**
     * 证件号码
     */
    @NotBlank(message = "证件号码不能为空")
    private String documentNumber;

    /**
     * 客户姓名
     */
    @NotBlank(message = "客户姓名不能为空")
    private String customerName;

    /**
     * CURP人口登记唯一码
     */
    private String curp;

    /**
     * RFC税号
     */
    private String rfc;

    /**
     * INE选举身份证号
     */
    private String ine;

    /**
     * 性别
     */
    private String gender;

    /**
     * 出生日期
     */
    private LocalDateTime birthday;

    /**
     * 国籍
     */
    private String nationality;

    /**
     * 出生州
     */
    private String birthState;

    /**
     * 婚姻状况
     */
    private String maritalStatus;

    /**
     * 赡养人数
     */
    private Integer dependents;

    /**
     * 学历
     */
    private String educationLevel;

    /**
     * 手机号
     */
    @NotBlank(message = "手机号不能为空")
    private String mobile;

    /**
     * 邮箱
     */
    private String email;

    /**
     * 语言偏好
     */
    private String lang;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
