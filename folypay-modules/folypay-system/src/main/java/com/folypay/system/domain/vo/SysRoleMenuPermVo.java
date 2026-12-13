package com.folypay.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 角色菜单权限视图
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
public class SysRoleMenuPermVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 角色ID
     */
    private Long roleId;

    /**
     * 权限字符串
     */
    private String perms;
}
