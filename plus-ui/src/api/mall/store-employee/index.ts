import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';
import type { StoreEmployeeForm, StoreEmployeeQuery, StoreEmployeeVo } from './types';

export const listStoreEmployee = (query?: StoreEmployeeQuery): AxiosPromise<StoreEmployeeVo[]> =>
  request({ url: '/mall/store-employee/list', method: 'get', params: query });

export const getStoreEmployee = (employeeId: string | number): AxiosPromise<StoreEmployeeVo> =>
  request({ url: `/mall/store-employee/${employeeId}`, method: 'get' });

export const addStoreEmployee = (data: StoreEmployeeForm) =>
  request({ url: '/mall/store-employee', method: 'post', data });

export const updateStoreEmployee = (data: StoreEmployeeForm) =>
  request({ url: '/mall/store-employee', method: 'put', data });

export const disableStoreEmployee = (employeeIds: string | number | Array<string | number>) =>
  request({ url: `/mall/store-employee/${employeeIds}`, method: 'delete' });
