package com.folypay.workflow.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 按钮权限
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
public class ButtonPermissionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 唯一编码
     */
    private String code;

    /**
     * 选项值
     */
    private String value;

    /**
     * 是否显示
     */
    private Boolean show;

    /**
     * button permission vo
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public ButtonPermissionVo() {
    }

    /**
     * button permission vo
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public ButtonPermissionVo(String code, Boolean show) {
        this.code = code;
        this.show = show;
    }

}
