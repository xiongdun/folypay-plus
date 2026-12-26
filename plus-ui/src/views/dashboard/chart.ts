import type { DashboardDailyItem } from '@/api/dashboard/types';

export const DEFAULT_TREND_DAYS = 14;
export const MAX_TREND_DAYS = 31;
export const DAY_MS = 24 * 60 * 60 * 1000;

export const CHART_COLORS = [
  '#2563eb',
  '#0ea5e9',
  '#14b8a6',
  '#f59e0b',
  '#ef4444',
  '#8b5cf6',
  '#94a3b8',
  '#6366f1',
  '#f97316'
];

export interface TrendRange {
  beginDate: string;
  endDate: string;
}

export interface TrendRangeNormalization extends TrendRange {
  adjusted: boolean;
  message?: string;
}

export interface ChartPalette {
  text: string;
  title: string;
  axis: string;
  split: string;
  surface: string;
  bar: string;
  barHover: string;
}

export interface ChartDatum {
  code?: string;
  label: string;
  count: number;
  color: string;
}

const DEFAULT_PALETTE: ChartPalette = {
  text: '#6b7280',
  title: '#1f2937',
  axis: '#e5e7eb',
  split: '#eef2f7',
  surface: '#ffffff',
  bar: '#93c5fd',
  barHover: '#2563eb'
};

export const colorForIndex = (index: number): string => CHART_COLORS[index % CHART_COLORS.length];

export const readChartPalette = (): ChartPalette => {
  if (typeof window === 'undefined' || typeof document === 'undefined') {
    return { ...DEFAULT_PALETTE };
  }
  const styles = getComputedStyle(document.documentElement);
  const read = (name: string, fallback: string) => styles.getPropertyValue(name).trim() || fallback;
  return {
    text: read('--app-text-muted', DEFAULT_PALETTE.text),
    title: read('--app-text-title', DEFAULT_PALETTE.title),
    axis: read('--app-surface-border', DEFAULT_PALETTE.axis),
    split: read('--app-surface-border', DEFAULT_PALETTE.split),
    surface: read('--app-surface-bg', DEFAULT_PALETTE.surface),
    bar: DEFAULT_PALETTE.bar,
    barHover: DEFAULT_PALETTE.barHover
  };
};

export const toDateString = (date: Date): string => {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
};

export const parseDateString = (value: string | undefined | null): Date | null => {
  if (!value) {
    return null;
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value.trim());
  if (!match) {
    return null;
  }
  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  const date = new Date(Date.UTC(year, month - 1, day));
  if (date.getUTCFullYear() !== year || date.getUTCMonth() !== month - 1 || date.getUTCDate() !== day) {
    return null;
  }
  return date;
};

const utcDayValue = (value: string): number | null => {
  const date = parseDateString(value);
  return date ? date.getTime() : null;
};

export const daysBetweenInclusive = (beginDate: string, endDate: string): number | null => {
  const begin = utcDayValue(beginDate);
  const end = utcDayValue(endDate);
  if (begin === null || end === null) {
    return null;
  }
  return Math.round((end - begin) / DAY_MS) + 1;
};

export const defaultTrendRange = (today: Date = new Date()): TrendRange => {
  const end = new Date(Date.UTC(today.getFullYear(), today.getMonth(), today.getDate()));
  const begin = new Date(end.getTime() - (DEFAULT_TREND_DAYS - 1) * DAY_MS);
  const formatUtc = (date: Date) => {
    const year = date.getUTCFullYear();
    const month = String(date.getUTCMonth() + 1).padStart(2, '0');
    const day = String(date.getUTCDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
  };
  return { beginDate: formatUtc(begin), endDate: formatUtc(end) };
};

/** 日期区间为空时取近 14 天；非法/倒序/超过 31 天时自动修正并提示。 */
export const normalizeTrendRange = (
  beginDate?: string,
  endDate?: string,
  today: Date = new Date()
): TrendRangeNormalization => {
  const fallback = defaultTrendRange(today);
  if (!beginDate || !endDate) {
    return { ...fallback, adjusted: false };
  }
  const begin = parseDateString(beginDate);
  const end = parseDateString(endDate);
  if (!begin || !end) {
    return { ...fallback, adjusted: true, message: '日期格式无效，已恢复默认区间' };
  }
  let normalizedBegin = beginDate.trim();
  let normalizedEnd = endDate.trim();
  let adjusted = false;
  let message: string | undefined;
  if (normalizedEnd < normalizedBegin) {
    [normalizedBegin, normalizedEnd] = [normalizedEnd, normalizedBegin];
    adjusted = true;
    message = '结束日期早于开始日期，已自动调整';
  }
  const days = daysBetweenInclusive(normalizedBegin, normalizedEnd) ?? 0;
  if (days > MAX_TREND_DAYS) {
    const endValue = parseDateString(normalizedEnd) as Date;
    const nextBegin = new Date(endValue.getTime() - (MAX_TREND_DAYS - 1) * DAY_MS);
    normalizedBegin = `${nextBegin.getUTCFullYear()}-${String(nextBegin.getUTCMonth() + 1).padStart(2, '0')}-${String(
      nextBegin.getUTCDate()
    ).padStart(2, '0')}`;
    adjusted = true;
    message = `日期区间最长 ${MAX_TREND_DAYS} 天，已自动截断开始日期`;
  }
  return { beginDate: normalizedBegin, endDate: normalizedEnd, adjusted, message };
};

export const isTrendDateDisabled = (
  value: Date,
  beginDate: string,
  endDate: string,
  which: 'begin' | 'end'
): boolean => {
  const target = toDateString(value);
  if (which === 'begin') {
    if (!endDate) {
      return false;
    }
    return target > endDate || (daysBetweenInclusive(target, endDate) ?? 0) > MAX_TREND_DAYS;
  }
  if (!beginDate) {
    return false;
  }
  return target < beginDate || (daysBetweenInclusive(beginDate, target) ?? 0) > MAX_TREND_DAYS;
};

export const percentLabel = (part: number, total: number): string => {
  if (!total || total <= 0 || !part || part <= 0) {
    return '0%';
  }
  const percent = (part / total) * 100;
  if (percent > 0 && percent < 1) {
    return '<1%';
  }
  return `${Math.round(percent)}%`;
};

export const summaryCenter = (items: ChartDatum[]): { value: string; label: string } => {
  const total = items.reduce((sum, item) => sum + item.count, 0);
  if (!total) {
    return { value: '0%', label: '暂无数据' };
  }
  const top = items.toSorted((a, b) => b.count - a.count)[0];
  return { value: percentLabel(top.count, total), label: top.label };
};

export const buildDonutOption = (items: ChartDatum[], palette: ChartPalette): Record<string, unknown> => {
  return {
    color: items.map(item => item.color),
    tooltip: {
      trigger: 'item',
      formatter: '{b}: {c} ({d}%)'
    },
    series: [
      {
        type: 'pie',
        radius: ['62%', '84%'],
        center: ['50%', '50%'],
        avoidLabelOverlap: true,
        label: { show: false },
        labelLine: { show: false },
        itemStyle: { borderColor: palette.surface, borderWidth: 2 },
        data: items.map(item => ({ name: item.label, value: item.count }))
      }
    ]
  };
};

export const buildBarOption = (daily: DashboardDailyItem[], palette: ChartPalette): Record<string, unknown> => {
  return {
    grid: { left: 12, right: 16, top: 24, bottom: 8, containLabel: true },
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    xAxis: {
      type: 'category',
      data: daily.map(item => item.date.slice(5)),
      axisLine: { lineStyle: { color: palette.axis } },
      axisTick: { show: false },
      axisLabel: { color: palette.text, fontSize: 11 }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: palette.split } },
      axisLabel: { color: palette.text }
    },
    series: [
      {
        type: 'bar',
        barMaxWidth: 22,
        data: daily.map(item => item.count),
        itemStyle: { color: palette.bar, borderRadius: [4, 4, 0, 0] },
        emphasis: { itemStyle: { color: palette.barHover } }
      }
    ]
  };
};
