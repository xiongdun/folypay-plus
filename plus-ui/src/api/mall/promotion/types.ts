export interface PromotionVO {
  /** 促销活动ID */
  promotionId: string | number;
  /** 西班牙语活动标题 */
  titleEs: string;
  /** 中文活动标题 */
  titleZh: string;
  /** 英文活动标题 */
  titleEn: string;
  /** 西班牙语活动描述 */
  descriptionEs: string;
  /** 中文活动描述 */
  descriptionZh: string;
  /** 英文活动描述 */
  descriptionEn: string;
  /** 封面图OSS文件编号 */
  coverOssId: string | number;
  /** 封面图地址 */
  coverUrl: string;
  /** 活动开始时间 */
  startTime: string;
  /** 活动结束时间 */
  endTime: string;
  /** 显示顺序 */
  sortOrder: number;
  /** 状态(ENABLE启用 DISABLE停用) */
  status: string;
  /** 关联的商品ID列表 */
  goodsIds: Array<string | number>;
  /** 备注 */
  remark: string;
  /** 创建时间 */
  createTime: string;
}

export interface PromotionForm extends BaseEntity {
  /** 促销活动ID */
  promotionId?: string | number;
  /** 西班牙语活动标题 */
  titleEs?: string;
  /** 中文活动标题 */
  titleZh?: string;
  /** 英文活动标题 */
  titleEn?: string;
  /** 西班牙语活动描述 */
  descriptionEs?: string;
  /** 中文活动描述 */
  descriptionZh?: string;
  /** 英文活动描述 */
  descriptionEn?: string;
  /** 封面图OSS文件编号 */
  coverOssId?: string;
  /** 活动开始时间 */
  startTime?: string;
  /** 活动结束时间 */
  endTime?: string;
  /** 显示顺序 */
  sortOrder?: number;
  /** 状态(ENABLE启用 DISABLE停用) */
  status?: string;
  /** 关联的商品ID列表 */
  goodsIds?: Array<string | number>;
  /** 备注 */
  remark?: string;
}

export interface PromotionQuery extends PageQuery {
  /** 西班牙语活动标题 */
  titleEs?: string;
  /** 状态 */
  status?: string;
}
