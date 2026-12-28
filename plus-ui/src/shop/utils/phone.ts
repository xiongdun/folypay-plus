/** 商城客户手机号前端预校验：最终以服务端规范化和验证码校验为准。 */
export const SHOP_PHONE_PATTERN = /^\s*\+?[0-9][0-9\s()\-]{8,18}[0-9]\s*$/;

export function isValidShopPhone(value: string | undefined | null): boolean {
  return !!value && SHOP_PHONE_PATTERN.test(value.trim());
}
