import type { CreditId } from '../common/types';

export interface CreditCustomerQuery extends PageQuery {
  id?: CreditId;
  applyId?: CreditId;
  customerId?: CreditId;
  customerNo?: string;
  customerName?: string;
  curp?: string;
  mobile?: string;
  processStatus?: string;
  bizStatus?: string;
  registerChannel?: string;
  params?: Record<string, any>;
}

export interface CreditCustomerListItemVO {
  id: CreditId;
  applyId?: CreditId;
  customerId?: CreditId;
  customerNo?: string;
  customerName?: string;
  curp?: string;
  mobile?: string;
  processStatus?: string;
  bizStatus?: string;
  registerChannel?: string;
  kycLevel?: string;
  createTime?: string;
}

export interface CreditCustomerSnapshotVO {
  id: CreditId;
  applyId?: CreditId;
  customerId?: CreditId;
  customerNo?: string;
  customerName?: string;
  curp?: string;
  rfc?: string;
  ine?: string;
  mobile?: string;
  email?: string;
  clabe?: string;
  bizStatus?: string;
  processStatus?: string;
  registerChannel?: string;
  [key: string]: any;
}

export interface CreditCustomerDetailVO {
  master?: Record<string, any>;
  snapshot: CreditCustomerSnapshotVO;
  addresses: Record<string, any>[];
  employments: Record<string, any>[];
  banks: Record<string, any>[];
  contacts: Record<string, any>[];
  guarantors: Record<string, any>[];
  consents: Record<string, any>[];
  verifications: Record<string, any>[];
  finances: Record<string, any>[];
  buros: Record<string, any>[];
  documents: Record<string, any>[];
  devices: Record<string, any>[];
}

export interface CreditCustomerSensitiveVO {
  snapshot: CreditCustomerSnapshotVO;
  documents: Record<string, any>[];
  verifications: Record<string, any>[];
}
