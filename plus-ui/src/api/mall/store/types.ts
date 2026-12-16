export interface StoreVO {
  /** 门店ID */
  storeId: string | number;
  /** 西班牙语门店名 */
  nameEs: string;
  /** 中文门店名 */
  nameZh: string;
  /** 英文门店名 */
  nameEn: string;
  /** 联系电话 */
  phone: string;
  /** 即时通讯号码 */
  whatsapp: string;
  /** 营业时间 */
  businessHours: string;
  /** 州 */
  state: string;
  /** 市/区 */
  municipality: string;
  /** 社区 */
  colonia: string;
  /** 街道 */
  street: string;
  /** 门牌号(外) */
  numExterior: string;
  /** 门牌号(内) */
  numInterior: string;
  /** 邮编 */
  postalCode: string;
  /** 参考地标 */
  addressReference: string;
  /** 纬度 */
  latitude: number;
  /** 经度 */
  longitude: number;
  /** 适用增值税率(百分比) */
  ivaRate: number;
  /** 是否支持到店自提(0否 1是) */
  supportPickup: string;
  /** 状态(ENABLE启用 DISABLE停用) */
  status: string;
  /** 显示顺序 */
  sortOrder: number;
  /** 备注 */
  remark: string;
  /** 创建时间 */
  createTime: string;
}

export interface StoreForm extends BaseEntity {
  /** 门店ID */
  storeId?: string | number;
  /** 西班牙语门店名 */
  nameEs?: string;
  /** 中文门店名 */
  nameZh?: string;
  /** 英文门店名 */
  nameEn?: string;
  /** 联系电话 */
  phone?: string;
  /** 即时通讯号码 */
  whatsapp?: string;
  /** 营业时间 */
  businessHours?: string;
  /** 州 */
  state?: string;
  /** 市/区 */
  municipality?: string;
  /** 社区 */
  colonia?: string;
  /** 街道 */
  street?: string;
  /** 门牌号(外) */
  numExterior?: string;
  /** 门牌号(内) */
  numInterior?: string;
  /** 邮编 */
  postalCode?: string;
  /** 参考地标 */
  addressReference?: string;
  /** 纬度 */
  latitude?: number;
  /** 经度 */
  longitude?: number;
  /** 适用增值税率(百分比) */
  ivaRate?: number;
  /** 是否支持到店自提(0否 1是) */
  supportPickup?: string;
  /** 状态(ENABLE启用 DISABLE停用) */
  status?: string;
  /** 显示顺序 */
  sortOrder?: number;
  /** 备注 */
  remark?: string;
}

export interface StoreQuery {
  /** 西班牙语门店名 */
  nameEs?: string;
  /** 状态 */
  status?: string;
  /** 州 */
  state?: string;
  /** 市/区 */
  municipality?: string;
  /** 邮编 */
  postalCode?: string;
}
