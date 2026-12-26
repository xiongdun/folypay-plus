import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';
import type {
  CreditLoanDashboard,
  DashboardPendingResult,
  DashboardTrendQuery,
  MallOrderDashboard,
  RiskDecisionDashboard
} from './types';

/** 网关保留 /credit、/risk、/mall 前缀，StripPrefix=1 后映射服务内 /admin/dashboard 与 /dashboard。 */
export const getCreditLoanDashboard = (params: DashboardTrendQuery): AxiosPromise<CreditLoanDashboard> => {
  return request({ url: '/credit/admin/dashboard/loan', method: 'get', params });
};

export const getCreditIntakePending = (): AxiosPromise<DashboardPendingResult> => {
  return request({ url: '/credit/admin/dashboard/intake', method: 'get' });
};

export const getCreditGrantPending = (): AxiosPromise<DashboardPendingResult> => {
  return request({ url: '/credit/admin/dashboard/grant', method: 'get' });
};

export const getCreditCollectionPending = (): AxiosPromise<DashboardPendingResult> => {
  return request({ url: '/credit/admin/dashboard/collection', method: 'get' });
};

export const getRiskDecisionDashboard = (params: DashboardTrendQuery): AxiosPromise<RiskDecisionDashboard> => {
  return request({ url: '/risk/dashboard/decision', method: 'get', params });
};

export const getRiskReviewPending = (): AxiosPromise<DashboardPendingResult> => {
  return request({ url: '/risk/dashboard/review', method: 'get' });
};

export const getRiskAlertPending = (): AxiosPromise<DashboardPendingResult> => {
  return request({ url: '/risk/dashboard/alert', method: 'get' });
};

export const getMallOrderDashboard = (params: DashboardTrendQuery): AxiosPromise<MallOrderDashboard> => {
  return request({ url: '/mall/dashboard/order', method: 'get', params });
};
