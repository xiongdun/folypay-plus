export interface CategoryVO {
  /** 分类ID */
  categoryId: string | number;
  /** 上级分类ID(0为一级分类,最多两级) */
  parentId: string | number;
  /** 西班牙语分类名 */
  nameEs: string;
  /** 中文分类名 */
  nameZh: string;
  /** 英文分类名 */
  nameEn: string;
  /** 分类图标OSS文件编号 */
  iconOssId: string | number;
  /** 分类图标地址 */
  iconUrl: string;
  /** 显示顺序 */
  sortOrder: number;
  /** 状态(ENABLE启用 DISABLE停用) */
  status: string;
  /** 备注 */
  remark: string;
  /** 创建时间 */
  createTime: string;
  /** 子分类 */
  children?: CategoryVO[];
}

export interface CategoryForm extends BaseEntity {
  /** 分类ID */
  categoryId?: string | number;
  /** 上级分类ID(0为一级分类,最多两级) */
  parentId?: string | number;
  /** 西班牙语分类名 */
  nameEs?: string;
  /** 中文分类名 */
  nameZh?: string;
  /** 英文分类名 */
  nameEn?: string;
  /** 分类图标OSS文件编号 */
  iconOssId?: string;
  /** 显示顺序 */
  sortOrder?: number;
  /** 状态(ENABLE启用 DISABLE停用) */
  status?: string;
  /** 备注 */
  remark?: string;
}

export interface CategoryQuery {
  /** 西班牙语分类名 */
  nameEs?: string;
  /** 上级分类ID */
  parentId?: string | number;
  /** 状态(ENABLE启用 DISABLE停用) */
  status?: string;
}
