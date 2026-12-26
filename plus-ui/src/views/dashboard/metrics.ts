import { getCreditLoanDashboard, getMallOrderDashboard, getRiskDecisionDashboard } from '@/api/dashboard';
import type { DashboardCountItem, DashboardDailyItem, DashboardTrendQuery } from '@/api/dashboard/types';
import type { ChartMetricConfig } from './config';

export interface MetricDashboardData {
  monthlyCounts: DashboardCountItem[];
  dailyTrend: DashboardDailyItem[];
}

/** 按图表指标所属业务域加载月度构成与每日趋势。 */
export const loadMetricDashboard = async (
  metric: ChartMetricConfig,
  query: DashboardTrendQuery
): Promise<MetricDashboardData> => {
  const response =
    metric.domain === 'credit'
      ? await getCreditLoanDashboard(query)
      : metric.domain === 'risk'
        ? await getRiskDecisionDashboard(query)
        : await getMallOrderDashboard(query);
  const data = response.data as Partial<MetricDashboardData> | undefined;
  return {
    monthlyCounts: Array.isArray(data?.monthlyCounts) ? data.monthlyCounts : [],
    dailyTrend: Array.isArray(data?.dailyTrend) ? data.dailyTrend : []
  };
};
