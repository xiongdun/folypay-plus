/** 首页统计状态数量项 */
export interface DashboardCountItem {
  code: string;
  label: string;
  count: number;
}

/** 首页统计每日数量项 */
export interface DashboardDailyItem {
  date: string;
  count: number;
}

/** 待办数量 */
export interface DashboardPendingResult {
  pendingCount: number;
}

/** 用信管理首页统计 */
export interface CreditLoanDashboard {
  statusCounts: DashboardCountItem[];
  monthlyCounts: DashboardCountItem[];
  dailyTrend: DashboardDailyItem[];
  pendingLoanCount: number;
}

/** 风险决策首页统计 */
export interface RiskDecisionDashboard {
  resultCounts: DashboardCountItem[];
  monthlyCounts: DashboardCountItem[];
  dailyTrend: DashboardDailyItem[];
}

/** 商城订单首页统计 */
export interface MallOrderDashboard {
  statusCounts: DashboardCountItem[];
  monthlyCounts: DashboardCountItem[];
  dailyTrend: DashboardDailyItem[];
  pendingCount: number;
}

/** 首页趋势与月度构成查询参数 */
export interface DashboardTrendQuery {
  month?: string;
  beginDate?: string;
  endDate?: string;
}
