/**
 * 门店请求目前复用后台 axios，业务失败会以 handled Error(message) 抛出且丢失业务 code。
 * 这里集中识别需要清理会话/短会的后端业务消息，未来后端返回稳定 code 时可在同一处兼容。
 */
function errorMessage(error: unknown): string {
  if (error instanceof Error) return error.message || '';
  if (typeof error === 'string') return error;
  const value = error as { message?: unknown; msg?: unknown } | undefined;
  return typeof value?.message === 'string' ? value.message : typeof value?.msg === 'string' ? value.msg : '';
}

function errorCode(error: unknown): string {
  return String((error as { code?: unknown } | undefined)?.code || '');
}

export function storeErrorStatus(error: unknown): number | undefined {
  const value = error as { status?: number; response?: { status?: number } } | undefined;
  return value?.status ?? value?.response?.status;
}

/** 门店被停用、员工映射被撤销或门店会话本身已失效：必须退出当前门店并重新登录。 */
export function isStoreAccessRevoked(error: unknown): boolean {
  if (['STORE_ACCESS_REVOKED', 'STORE_SESSION_INVALID'].includes(errorCode(error))) return true;
  return /门店已停用或员工访问权限已撤销|门店会话无效/.test(errorMessage(error));
}

/** 上传短会已被重新出码/撤销，或 ticket 本身无效/过期/已使用。 */
export function isUploadSessionInvalid(error: unknown): boolean {
  if (['UPLOAD_SESSION_INVALID', 'TICKET_REUSED', 'TICKET_EXPIRED', 'TICKET_REVOKED'].includes(errorCode(error))) return true;
  return /上传会话无效|上传会话订单不存在|上传凭证无效|上传凭证已使用、过期或撤销/.test(errorMessage(error));
}

/** 按原 deliveryRequestId 查单时后端没有这条交付请求（客户端超时且事务未落库）。 */
export function isDeliveryNotFound(error: unknown): boolean {
  if (errorCode(error) === 'DELIVERY_NOT_FOUND') return true;
  return /交付请求不存在/.test(errorMessage(error));
}
