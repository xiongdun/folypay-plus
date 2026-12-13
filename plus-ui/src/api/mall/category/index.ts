import type { CategoryForm, CategoryQuery, CategoryVO } from '@/api/mall/category/types';
import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';

/**
 * 查询商品分类列表
 */
export const listCategory = (query?: CategoryQuery): AxiosPromise<CategoryVO[]> => {
  return request({
    url: '/mall/category/list',
    method: 'get',
    params: query
  });
};

/**
 * 查询商品分类详细
 */
export const getCategory = (categoryId: string | number): AxiosPromise<CategoryVO> => {
  return request({
    url: '/mall/category/' + categoryId,
    method: 'get'
  });
};

/**
 * 新增商品分类
 */
export const addCategory = (data: CategoryForm) => {
  return request({
    url: '/mall/category',
    method: 'post',
    data: data
  });
};

/**
 * 修改商品分类
 */
export const updateCategory = (data: CategoryForm) => {
  return request({
    url: '/mall/category',
    method: 'put',
    data: data
  });
};

/**
 * 删除商品分类
 */
export const delCategory = (categoryId: string | number | Array<string | number>) => {
  return request({
    url: '/mall/category/' + categoryId,
    method: 'delete'
  });
};
