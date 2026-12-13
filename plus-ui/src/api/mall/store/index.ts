import type { StoreForm, StoreQuery, StoreVO } from '@/api/mall/store/types';
import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';

/**
 * 查询门店列表
 */
export const listStore = (query?: StoreQuery): AxiosPromise<StoreVO[]> => {
  return request({
    url: '/mall/store/list',
    method: 'get',
    params: query
  });
};

/**
 * 查询门店详细
 */
export const getStore = (storeId: string | number): AxiosPromise<StoreVO> => {
  return request({
    url: '/mall/store/' + storeId,
    method: 'get'
  });
};

/**
 * 新增门店
 */
export const addStore = (data: StoreForm) => {
  return request({
    url: '/mall/store',
    method: 'post',
    data: data
  });
};

/**
 * 修改门店
 */
export const updateStore = (data: StoreForm) => {
  return request({
    url: '/mall/store',
    method: 'put',
    data: data
  });
};

/**
 * 删除门店
 */
export const delStore = (storeId: string | number | Array<string | number>) => {
  return request({
    url: '/mall/store/' + storeId,
    method: 'delete'
  });
};
