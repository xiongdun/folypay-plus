export interface OrderItemVO {
  /** 订单明细ID */
  orderItemId: string | number;
  /** 订单ID */
  orderId: string | number;
  /** 商品ID */
  goodsId: string | number;
  /** 下单时西班牙语商品名 */
  goodsNameEs: string;
  /** 下单时中文商品名 */
  goodsNameZh: string;
  /** 下单时英文商品名 */
  goodsNameEn: string;
  /** 下单时商品封面图OSS文件编号 */
  imageOssId: string | number;
  /** 商品封面图地址 */
  imageUrl: string;
  /** 下单时单价(含增值税) */
  price: number;
  /** 购买数量 */
  quantity: number;
  /** 小计金额(含增值税) */
  subtotalAmount: number;
}

export interface OrderVO {
  /** 订单ID */
  orderId: string | number;
  /** 订单编号 */
  orderNo: string;
  /** 取货码 */
  pickupCode: string;
  /** 下单客户账号ID */
  userId: string | number;
  /** 自提门店ID */
  storeId: string | number;
  /** 下单时西班牙语门店名 */
  storeNameEs: string;
  /** 下单时中文门店名 */
  storeNameZh: string;
  /** 下单时英文门店名 */
  storeNameEn: string;
  /** 联系人姓名 */
  contactName: string;
  /** 联系电话 */
  contactPhone: string;
  /** 应付总金额(含增值税) */
  totalAmount: number;
  /** 增值税率(百分比) */
  ivaRate: number;
  /** 增值税额 */
  ivaAmount: number;
  /** 税前金额 */
  subtotalAmount: number;
  /** 币种 */
  currency: string;
  /** 是否需要发票(0否 1是) */
  invoiceRequired: string;
  /** 发票购方税号 */
  invoiceRfc: string;
  /** 发票购方名称 */
  invoiceName: string;
  /** 发票购方税务身份 */
  invoiceTaxRegime: string;
  /** 发票购方税务地址邮编 */
  invoicePostalCode: string;
  /** 支付方式 */
  payType: string;
  /** 首付金额(分期) */
  downPayment: number;
  /** 分期金额 */
  installmentAmount: number;
  /** 分期期数 */
  installmentTerm: number;
  /** 授信申请编号 */
  creditApplyNo: string;
  /** 授信合同编号 */
  creditContractNo: string;
  /** 借据编号(仅最终放款成功) */
  billNo: string;
  /** 用信请求编号 */
  loanRequestId: string;
  /** 最近用信结果或失败原因 */
  loanResultMessage: string;
  /** 订单状态(UNPAID/PENDING_CREDIT/CREDIT_APPROVED/DISBURSING/LOAN_REJECTED/REPAYING等) */
  status: string;
  /** 完成时间 */
  finishTime: string;
  /** 门店交付确认时间 */
  deliverTime: string;
  /** 最终放款成功/还款开始时间 */
  repayStartTime: string;
  /** 取消时间 */
  cancelTime: string;
  /** 取消方(CUSTOMER客户 ADMIN后台) */
  cancelBy: string;
  /** 取消原因 */
  cancelReason: string;
  /** 信贷取消请求编号 */
  creditCancelRequestId: string;
  /** 信贷取消处理状态(PENDING/SUCCESS/REJECTED) */
  creditCancelStatus: string;
  /** 客户下单留言 */
  userRemark: string;
  /** 订单明细 */
  items: OrderItemVO[];
  /** 下单时间 */
  createTime: string;
}

export interface OrderQuery extends PageQuery {
  /** 订单编号 */
  orderNo?: string;
  /** 下单客户账号ID */
  userId?: string | number;
  /** 自提门店ID */
  storeId?: string | number;
  /** 订单状态 */
  status?: string;
  /** 支付方式 */
  payType?: string;
}
