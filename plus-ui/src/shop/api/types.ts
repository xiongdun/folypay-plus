/**
 * 商城对客接口的返回对象与入参类型
 */

export interface AppGoods {
  goodsId: string | number;
  categoryId: string | number;
  categoryName: string;
  /** 商品名称(已按请求语言解析) */
  name: string;
  description: string;
  /** 售价(含增值税) */
  price: number;
  /** 划线价 */
  originalPrice?: number;
  currency: string;
  inStock: boolean;
  brand: string;
  model: string;
  warrantyMonths: number;
  coverUrl: string;
  /** 详情图地址(逗号分隔) */
  imageUrls: string;
}

export interface AppCategory {
  categoryId: string | number;
  /** 上级分类ID,0 为一级分类 */
  parentId: string | number;
  name: string;
  iconUrl: string;
  sortOrder: number;
}

export interface AppBanner {
  bannerId: string | number;
  title: string;
  imageUrl: string;
  /** 点击动作:NONE 无、GOODS 商品详情、PROMOTION 促销活动、URL 外部地址 */
  targetType: string;
  targetValue: string;
}

export interface AppPromotion {
  promotionId: string | number;
  title: string;
  description: string;
  coverUrl: string;
  startTime: string;
  endTime: string;
  goods: AppGoods[];
}

export interface AppHome {
  banners: AppBanner[];
  categories: AppCategory[];
  hotGoods: AppGoods[];
  promotions: AppPromotion[];
}

export interface AppStore {
  storeId: string | number;
  name: string;
  phone: string;
  whatsapp: string;
  businessHours: string;
  state: string;
  municipality: string;
  colonia: string;
  street: string;
  numExterior: string;
  numInterior: string;
  postalCode: string;
  addressReference: string;
  fullAddress: string;
  latitude: number;
  longitude: number;
  ivaRate: number;
  /** 是否支持到店自提(0否 1是) */
  supportPickup: string;
  /** 距客户的直线距离(公里),未提供位置时为空 */
  distanceKm?: number;
}

export interface OrderItem {
  orderItemId: string | number;
  goodsId: string | number;
  goodsNameEs: string;
  goodsNameZh: string;
  goodsNameEn: string;
  imageUrl: string;
  price: number;
  quantity: number;
  subtotalAmount: number;
}

export interface AppOrder {
  orderId: string | number;
  orderNo: string;
  pickupCode: string;
  storeId: string | number;
  storeNameEs: string;
  storeNameZh: string;
  storeNameEn: string;
  contactName: string;
  contactPhone: string;
  totalAmount: number;
  ivaRate: number;
  ivaAmount: number;
  subtotalAmount: number;
  currency: string;
  invoiceRequired: string;
  invoiceRfc: string;
  invoiceName: string;
  invoiceTaxRegime: string;
  invoicePostalCode: string;
  payType: string;
  source?: string;
  /** 全款订单服务端阶段:PENDING_PAYMENT、PAYMENT_CONFIRM、DELIVERY、COMPLETED; 取消订单为空 */
  fullPayStage?: string | null;
  /** 订单状态:UNPAID 待付款、COMPLETED 已完成、CANCELLED 已取消 */
  status: string;
  finishTime: string;
  cancelTime: string;
  cancelBy: string;
  cancelReason: string;
  userRemark: string;
  items: OrderItem[];
  createTime: string;
}

export interface OrderCreateItem {
  goodsId: string | number;
  quantity: number;
}

export interface OrderCreateData {
  storeId: string | number;
  contactName: string;
  contactPhone: string;
  invoiceRequired?: string;
  invoiceRfc?: string;
  invoiceName?: string;
  invoiceTaxRegime?: string;
  invoicePostalCode?: string;
  userRemark?: string;
  items: OrderCreateItem[];
}

export interface MemberPreference {
  lang?: string;
  defaultStoreId?: string | number;
  lastLatitude?: number;
  lastLongitude?: number;
}
