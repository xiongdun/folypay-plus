export type MallCollectionOrderId = string | number;

export interface MallCollectionOrderQuery extends PageQuery {
  businessNo?: string;
  sourceType?: string;
  channel?: string;
  provider?: string;
  status?: string;
  beginTime?: string;
  endTime?: string;
}

export interface MallCollectionOrderOpsVO {
  collectionId: MallCollectionOrderId;
  collectionNo?: string;
  orderId?: MallCollectionOrderId;
  orderNo?: string;
  orderStatus?: string;
  payType?: string;
  sourceType?: string;
  channel?: string;
  provider?: string;
  amount?: number | string;
  currency?: string;
  status?: string;
  channelTradeNo?: string;
  registeredAt?: string;
  confirmedAt?: string;
  paidAt?: string;
  failureCode?: string;
  failureMessage?: string;
  createTime?: string;
}

export interface MallCollectionGoodsOpsVO {
  goodsId?: MallCollectionOrderId;
  goodsNameZh?: string;
  goodsNameEs?: string;
  goodsNameEn?: string;
  quantity?: number;
  price?: number | string;
  subtotalAmount?: number | string;
}

export interface MallCollectionRefundOpsVO {
  refundId: MallCollectionOrderId;
  refundNo?: string;
  amount?: number | string;
  currency?: string;
  sourceType?: string;
  channel?: string;
  status?: string;
  requestId?: string;
  registeredByEmployeeId?: MallCollectionOrderId;
  registeredAt?: string;
  confirmedByCustomerId?: MallCollectionOrderId;
  confirmedAt?: string;
  channelRefundNo?: string;
  paidAt?: string;
  failureMessage?: string;
  createTime?: string;
}

export interface MallCollectionOrderOpsDetailVO extends MallCollectionOrderOpsVO {
  purchaseProcessId?: MallCollectionOrderId;
  customerUserId?: MallCollectionOrderId;
  storeId?: MallCollectionOrderId;
  storeNameZh?: string;
  storeNameEs?: string;
  storeNameEn?: string;
  contactName?: string;
  contactPhone?: string;
  requestId?: string;
  expiresAt?: string;
  registeredByEmployeeId?: MallCollectionOrderId;
  confirmedByCustomerId?: MallCollectionOrderId;
  rejectedAt?: string;
  rejectReason?: string;
  goods: MallCollectionGoodsOpsVO[];
  refunds: MallCollectionRefundOpsVO[];
}
