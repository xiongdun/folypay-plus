export interface PurchaseResumeSnapshot {
  processNo: string;
  verified: boolean;
  orderNo: string;
}

export interface ResolvedPurchaseContext {
  processNo: string;
  changed: boolean;
  fromQuery: boolean;
  verified: boolean;
  orderNo: string;
}

export function normalizeProcessNo(value: unknown): string {
  return typeof value === 'string' ? value.trim() : '';
}

export function parsePurchaseResume(raw: string | null): PurchaseResumeSnapshot {
  try {
    const saved = JSON.parse(raw || '{}') as Record<string, unknown>;
    const processNo = normalizeProcessNo(saved.processNo);
    return {
      processNo,
      verified: Boolean(saved.verified && processNo),
      orderNo: processNo && typeof saved.orderNo === 'string' ? saved.orderNo : ''
    };
  } catch {
    return { processNo: '', verified: false, orderNo: '' };
  }
}

/** 地址中的流程号优先；带流程号进入时必须由服务端状态恢复核验与当前订单。 */
export function resolvePurchaseResume(queryProcessNo: unknown, saved: PurchaseResumeSnapshot): ResolvedPurchaseContext {
  const queryNo = normalizeProcessNo(queryProcessNo);
  if (queryNo) {
    return {
      processNo: queryNo,
      changed: queryNo !== saved.processNo,
      fromQuery: true,
      verified: false,
      orderNo: ''
    };
  }
  return {
    processNo: saved.processNo,
    changed: false,
    fromQuery: false,
    verified: saved.verified,
    orderNo: saved.orderNo
  };
}
