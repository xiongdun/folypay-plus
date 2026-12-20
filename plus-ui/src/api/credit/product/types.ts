export interface CreditProductQuery extends PageQuery {
  productCode?: string;
  productName?: string;
  productType?: string;
  bizStatus?: string;
  params?: Record<string, any>;
}

export interface CreditProductVO {
  productId: string | number;
  productCode?: string;
  productName?: string;
  productNameEs?: string;
  productType?: string;
  currency?: string;
  creditMode?: string;
  minAmount?: number;
  maxAmount?: number;
  minTerm?: number;
  maxTerm?: number;
  termUnit?: string;
  interestRate?: number;
  catRate?: number;
  overdueRate?: number;
  lateFee?: number;
  taxRate?: number;
  feeRate?: number;
  repayMethod?: string;
  supportChannels?: string;
  graceDays?: number;
  effectiveDate?: string;
  expireDate?: string;
  bizStatus?: string;
  riskAutoGrant?: string;
  remark?: string;
  rowVersion?: string;
  updateTime?: string;
  createTime?: string;
}

export type CreditProductForm = Partial<CreditProductVO> & {
  productCode: string;
  productName: string;
  productType: string;
  interestRate: number;
  expectedVersion?: string;
};
