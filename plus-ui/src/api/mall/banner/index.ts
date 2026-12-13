import type { BannerForm, BannerQuery, BannerVO } from '@/api/mall/banner/types';
import type { PageResult } from '@/api/types';
import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';

/**
 * 查询轮播图列表
 */
export const listBanner = (query?: BannerQuery): AxiosPromise<PageResult<BannerVO>> => {
  return request({
    url: '/mall/banner/list',
    method: 'get',
    params: query
  });
};

/**
 * 查询轮播图详细
 */
export const getBanner = (bannerId: string | number): AxiosPromise<BannerVO> => {
  return request({
    url: '/mall/banner/' + bannerId,
    method: 'get'
  });
};

/**
 * 新增轮播图
 */
export const addBanner = (data: BannerForm) => {
  return request({
    url: '/mall/banner',
    method: 'post',
    data: data
  });
};

/**
 * 修改轮播图
 */
export const updateBanner = (data: BannerForm) => {
  return request({
    url: '/mall/banner',
    method: 'put',
    data: data
  });
};

/**
 * 删除轮播图
 */
export const delBanner = (bannerId: string | number | Array<string | number>) => {
  return request({
    url: '/mall/banner/' + bannerId,
    method: 'delete'
  });
};
