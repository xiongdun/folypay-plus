import type { AxiosPromise } from '@/utils/api-types';
import type { PageResult } from '@/api/types';
import request from '@/utils/request';
import type {
  PostloanObservationResult,
  PostloanPreviewResult,
  PostloanStrategyActionForm,
  PostloanStrategyCreateForm,
  PostloanStrategyPreviewForm,
  PostloanStrategyQuery,
  PostloanStrategyVersionVO,
} from './types';

const base = '/risk/postloan-strategy';

export const listPostloanStrategies = (query?: PostloanStrategyQuery): AxiosPromise<PageResult<PostloanStrategyVersionVO>> =>
  request({ url: `${base}/list`, method: 'get', params: query });

export const getPostloanStrategy = (versionId: string | number): AxiosPromise<PostloanStrategyVersionVO> =>
  request({ url: `${base}/${versionId}`, method: 'get' });

export const previewPostloanStrategy = (data: PostloanStrategyPreviewForm): AxiosPromise<PostloanPreviewResult> =>
  request({ url: `${base}/preview`, method: 'post', data });

export const createPostloanStrategy = (data: PostloanStrategyCreateForm): AxiosPromise<PostloanStrategyVersionVO> =>
  request({ url: base, method: 'post', data });

export const approvePostloanStrategy = (versionId: string | number, data: PostloanStrategyActionForm) =>
  request({ url: `${base}/${versionId}/approve`, method: 'post', data });

export const rejectPostloanStrategy = (versionId: string | number, data: PostloanStrategyActionForm) =>
  request({ url: `${base}/${versionId}/reject`, method: 'post', data });

export const activatePostloanStrategy = (versionId: string | number, data: PostloanStrategyActionForm) =>
  request({ url: `${base}/${versionId}/activate`, method: 'post', data });

export const pausePostloanStrategy = (versionId: string | number, data: PostloanStrategyActionForm) =>
  request({ url: `${base}/${versionId}/pause`, method: 'post', data });

export const stopPostloanStrategy = (versionId: string | number, data: PostloanStrategyActionForm) =>
  request({ url: `${base}/${versionId}/stop`, method: 'post', data });

export const rollbackPostloanStrategy = (versionId: string | number, data: PostloanStrategyActionForm) =>
  request({ url: `${base}/${versionId}/rollback`, method: 'post', data });

export const observePostloanStrategy = (versionId: string | number, params?: { from?: string; to?: string; limit?: number }): AxiosPromise<PostloanObservationResult> =>
  request({ url: `${base}/${versionId}/observation`, method: 'get', params });
