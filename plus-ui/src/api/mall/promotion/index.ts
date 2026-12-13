import type { PromotionForm, PromotionQuery, PromotionVO } from '@/api/mall/promotion/types';
import type { PageResult } from '@/api/types';
import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';

/**
 * 查询促销活动列表
 */
export const listPromotion = (query?: PromotionQuery): AxiosPromise<PageResult<PromotionVO>> => {
  return request({
    url: '/mall/promotion/list',
    method: 'get',
    params: query
  });
};

/**
 * 查询促销活动详细
 */
export const getPromotion = (promotionId: string | number): AxiosPromise<PromotionVO> => {
  return request({
    url: '/mall/promotion/' + promotionId,
    method: 'get'
  });
};

/**
 * 新增促销活动
 */
export const addPromotion = (data: PromotionForm) => {
  return request({
    url: '/mall/promotion',
    method: 'post',
    data: data
  });
};

/**
 * 修改促销活动
 */
export const updatePromotion = (data: PromotionForm) => {
  return request({
    url: '/mall/promotion',
    method: 'put',
    data: data
  });
};

/**
 * 删除促销活动
 */
export const delPromotion = (promotionId: string | number | Array<string | number>) => {
  return request({
    url: '/mall/promotion/' + promotionId,
    method: 'delete'
  });
};
