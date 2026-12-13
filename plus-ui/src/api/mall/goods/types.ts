export interface GoodsVO {
  /** 商品ID */
  goodsId: string | number;
  /** 所属分类ID */
  categoryId: string | number;
  /** 商品编码 */
  goodsCode: string;
  /** 品牌 */
  brand: string;
  /** 型号 */
  model: string;
  /** 西班牙语商品名 */
  nameEs: string;
  /** 中文商品名 */
  nameZh: string;
  /** 英文商品名 */
  nameEn: string;
  /** 西班牙语商品描述 */
  descriptionEs: string;
  /** 中文商品描述 */
  descriptionZh: string;
  /** 英文商品描述 */
  descriptionEn: string;
  /** 售价(含增值税) */
  price: number;
  /** 划线价 */
  originalPrice: number;
  /** 币种 */
  currency: string;
  /** 库存数量 */
  stockQuantity: number;
  /** 保修月数 */
  warrantyMonths: number;
  /** 封面图OSS文件编号 */
  coverOssId: string | number;
  /** 封面图地址 */
  coverUrl: string;
  /** 详情图OSS文件编号(逗号分隔) */
  imageOssIds: string;
  /** 详情图地址(逗号分隔) */
  imageUrls: string;
  /** 上架状态(ON_SHELF上架 OFF_SHELF下架) */
  status: string;
  /** 是否热门商品(0否 1是) */
  isHot: string;
  /** 显示顺序 */
  sortOrder: number;
  /** 备注 */
  remark: string;
  /** 创建时间 */
  createTime: string;
}

export interface GoodsForm extends BaseEntity {
  /** 商品ID */
  goodsId?: string | number;
  /** 所属分类ID */
  categoryId?: string | number;
  /** 商品编码 */
  goodsCode?: string;
  /** 品牌 */
  brand?: string;
  /** 型号 */
  model?: string;
  /** 西班牙语商品名 */
  nameEs?: string;
  /** 中文商品名 */
  nameZh?: string;
  /** 英文商品名 */
  nameEn?: string;
  /** 西班牙语商品描述 */
  descriptionEs?: string;
  /** 中文商品描述 */
  descriptionZh?: string;
  /** 英文商品描述 */
  descriptionEn?: string;
  /** 售价(含增值税) */
  price?: number;
  /** 划线价 */
  originalPrice?: number;
  /** 币种 */
  currency?: string;
  /** 库存数量 */
  stockQuantity?: number;
  /** 保修月数 */
  warrantyMonths?: number;
  /** 封面图OSS文件编号 */
  coverOssId?: string;
  /** 详情图OSS文件编号(逗号分隔) */
  imageOssIds?: string;
  /** 上架状态(ON_SHELF上架 OFF_SHELF下架) */
  status?: string;
  /** 是否热门商品(0否 1是) */
  isHot?: string;
  /** 显示顺序 */
  sortOrder?: number;
  /** 备注 */
  remark?: string;
}

export interface GoodsQuery extends PageQuery {
  /** 西班牙语商品名 */
  nameEs?: string;
  /** 商品编码 */
  goodsCode?: string;
  /** 所属分类ID */
  categoryId?: string | number;
  /** 上架状态 */
  status?: string;
  /** 是否热门商品 */
  isHot?: string;
}
