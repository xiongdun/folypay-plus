import type { EvidenceDraft, StoreOrder } from '@/store/api/types';

export class MemoryStorage implements Storage {
  private values = new Map<string, string>();
  get length(): number { return this.values.size; }
  clear(): void { this.values.clear(); }
  getItem(key: string): string | null { return this.values.get(key) ?? null; }
  key(index: number): string | null { return [...this.values.keys()][index] ?? null; }
  removeItem(key: string): void { this.values.delete(key); }
  setItem(key: string, value: string): void { this.values.set(key, String(value)); }
}

export function evidence(orderNo = 'ORDER-1'): EvidenceDraft {
  return {
    orderNo,
    vin: '1HGCM82633A004352',
    images: {
      STAMP: 'oss://store/evidence/ORDER-1/stamp',
      FRONT: 'oss://store/evidence/ORDER-1/front',
      REAR: 'oss://store/evidence/ORDER-1/rear',
      LEFT: 'oss://store/evidence/ORDER-1/left',
      RIGHT: 'oss://store/evidence/ORDER-1/right'
    },
    emergencyContactName: 'Contact',
    emergencyContactPhone: '+520000000000',
    authorizationConfirmed: true,
    version: 1
  };
}

export function order(overrides: Partial<StoreOrder> = {}): StoreOrder {
  return {
    orderId: 1,
    orderNo: 'ORDER-1',
    storeId: 10,
    employeeId: 7,
    customerName: 'C*',
    customerPhone: '+52****00',
    source: 'STORE_PC',
    vin: '1HG***********352',
    purchaseProcessId: null,
    processNo: null,
    payType: 'INSTALLMENT',
    goodsNameZh: '商品',
    goodsNameEs: 'Producto',
    goodsNameEn: 'Product',
    goodsQuantity: 1,
    status: 'CREDIT_APPROVED',
    currentStep: 'READY',
    version: 20,
    createTime: '2026-12-19T00:00:00Z',
    timeline: [],
    evidence: evidence(),
    ...overrides
  };
}
