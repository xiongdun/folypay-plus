import type { GoodsForm, GoodsQuery, GoodsVO } from '@/api/mall/goods/types';
import type { PageResult } from '@/api/types';
import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';

/**
 * 查询商品列表
 */
export const listGoods = (query?: GoodsQuery): AxiosPromise<PageResult<GoodsVO>> => {
  return request({
    url: '/mall/goods/list',
    method: 'get',
    params: query
  });
};

/**
 * 查询商品详细
 */
export const getGoods = (goodsId: string | number): AxiosPromise<GoodsVO> => {
  return request({
    url: '/mall/goods/' + goodsId,
    method: 'get'
  });
};

/**
 * 新增商品
 */
export const addGoods = (data: GoodsForm) => {
  return request({
    url: '/mall/goods',
    method: 'post',
    data: data
  });
};

/**
 * 修改商品
 */
export const updateGoods = (data: GoodsForm) => {
  return request({
    url: '/mall/goods',
    method: 'put',
    data: data
  });
};

/**
 * 删除商品
 */
export const delGoods = (goodsId: string | number | Array<string | number>) => {
  return request({
    url: '/mall/goods/' + goodsId,
    method: 'delete'
  });
};
