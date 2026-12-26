/** 权限判断：超管拥有 *:*:* 或 admin 角色。 */
export interface PermissionContext {
  permissions: string[];
  roles: string[];
}

export const ALL_PERMISSION = '*:*:*';
export const SUPER_ADMIN_ROLE = 'admin';

export const isSuperAdmin = (ctx: PermissionContext): boolean => {
  return ctx.permissions.includes(ALL_PERMISSION) || ctx.roles.includes(SUPER_ADMIN_ROLE);
};

export const hasPermission = (ctx: PermissionContext, permission: string): boolean => {
  return isSuperAdmin(ctx) || ctx.permissions.includes(permission);
};

/** 任意一项权限命中即可；空权限数组表示登录即可访问。 */
export const hasAnyPermission = (ctx: PermissionContext, permissions: string[]): boolean => {
  if (permissions.length === 0) {
    return true;
  }
  return isSuperAdmin(ctx) || permissions.some(permission => ctx.permissions.includes(permission));
};

export const filterByPermission = <T extends { permissions: string[] }>(
  items: T[],
  ctx: PermissionContext
): T[] => {
  return items.filter(item => hasAnyPermission(ctx, item.permissions));
};
