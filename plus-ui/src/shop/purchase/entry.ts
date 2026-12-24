/** 到店流程入口类型 */
export type PurchaseEntryType = 'APPOINTMENT_VISIT' | 'BUY_IN_STORE';

/**
 * 从路由参数解析到店流程入口类型,非法值返回 null
 */
export function parsePurchaseEntry(value: unknown): PurchaseEntryType | null {
  return value === 'APPOINTMENT_VISIT' || value === 'BUY_IN_STORE' ? value : null;
}
