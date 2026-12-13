export interface BannerVO {
  /** 轮播图ID */
  bannerId: string | number;
  /** 西班牙语标题 */
  titleEs: string;
  /** 中文标题 */
  titleZh: string;
  /** 英文标题 */
  titleEn: string;
  /** 图片OSS文件编号 */
  imageOssId: string | number;
  /** 图片地址 */
  imageUrl: string;
  /** 点击动作(NONE无 GOODS商品详情 PROMOTION促销活动 URL外部地址) */
  targetType: string;
  /** 点击目标值 */
  targetValue: string;
  /** 显示顺序 */
  sortOrder: number;
  /** 状态(ENABLE启用 DISABLE停用) */
  status: string;
  /** 备注 */
  remark: string;
  /** 创建时间 */
  createTime: string;
}

export interface BannerForm extends BaseEntity {
  /** 轮播图ID */
  bannerId?: string | number;
  /** 西班牙语标题 */
  titleEs?: string;
  /** 中文标题 */
  titleZh?: string;
  /** 英文标题 */
  titleEn?: string;
  /** 图片OSS文件编号 */
  imageOssId?: string;
  /** 点击动作 */
  targetType?: string;
  /** 点击目标值 */
  targetValue?: string;
  /** 显示顺序 */
  sortOrder?: number;
  /** 状态(ENABLE启用 DISABLE停用) */
  status?: string;
  /** 备注 */
  remark?: string;
}

export interface BannerQuery extends PageQuery {
  /** 西班牙语标题 */
  titleEs?: string;
  /** 状态 */
  status?: string;
}
