<template>
  <DashboardCard title="月度业务构成">
    <template #extra>
      <el-select
        v-if="availableMetrics.length > 1"
        v-model="selectedMetricKey"
        size="small"
        class="dashboard-control"
      >
        <el-option v-for="metric in availableMetrics" :key="metric.key" :label="metric.label" :value="metric.key" />
      </el-select>
      <el-date-picker
        v-model="month"
        type="month"
        value-format="YYYY-MM"
        format="YYYY-MM"
        size="small"
        placeholder="选择月份"
        :clearable="false"
        class="dashboard-control dashboard-control--month"
      />
    </template>

    <DashboardState
      :loading="loading"
      :error="error"
      error-text="月度构成加载失败"
      :rows="5"
      @retry="load"
    >
      <div v-if="total === 0" class="chart-empty">
        <el-empty description="所选月份暂无业务数据" :image-size="64" />
      </div>
      <div v-else class="donut-layout">
        <div class="donut-wrap">
          <EChart :option="chartOption" height="200px" />
          <div class="donut-center">
            <strong>{{ center.value }}</strong>
            <span>{{ center.label }}</span>
          </div>
        </div>
        <ul class="donut-legend">
          <li v-for="item in legendItems" :key="item.code" class="donut-legend__item">
            <span class="donut-legend__dot" :style="{ background: item.color }" />
            <span class="donut-legend__label">{{ item.label }}</span>
            <strong class="donut-legend__count">{{ item.count }}</strong>
            <span class="donut-legend__percent">{{ percentLabel(item.count, total) }}</span>
          </li>
        </ul>
      </div>
    </DashboardState>
  </DashboardCard>
</template>

<script setup lang="ts">
import type { DashboardCountItem } from '@/api/dashboard/types';
import { useUserStore } from '@/store/modules/user';
import { buildDonutOption, colorForIndex, percentLabel, summaryCenter, type ChartDatum } from '../chart';
import { CHART_METRICS } from '../config';
import { loadMetricDashboard } from '../metrics';
import { filterByPermission } from '../permissions';
import { useChartPalette } from '../useChartPalette';
import DashboardCard from './DashboardCard.vue';
import DashboardState from './DashboardState.vue';
import EChart from './EChart.vue';

const currentMonth = (date = new Date()) => {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`;
};

const userStore = useUserStore();
const palette = useChartPalette();
const permissionCtx = computed(() => ({ permissions: userStore.permissions, roles: userStore.roles }));
const availableMetrics = computed(() => filterByPermission(CHART_METRICS, permissionCtx.value));

const selectedMetricKey = ref(availableMetrics.value[0]?.key || '');
const selectedMetric = computed(() => availableMetrics.value.find(metric => metric.key === selectedMetricKey.value));
const month = ref(currentMonth());

const loading = ref(false);
const error = ref(false);
const items = ref<DashboardCountItem[]>([]);

const load = async () => {
  const metric = selectedMetric.value;
  if (!metric) {
    return;
  }
  loading.value = true;
  error.value = false;
  try {
    const data = await loadMetricDashboard(metric, { month: month.value });
    items.value = data.monthlyCounts;
  } catch {
    error.value = true;
  } finally {
    loading.value = false;
  }
};

const legendItems = computed<ChartDatum[]>(() => {
  return items.value.map((item, index) => ({
    code: item.code,
    label: item.label,
    count: item.count,
    color: colorForIndex(index)
  }));
});

const positiveItems = computed(() => legendItems.value.filter(item => item.count > 0));
const total = computed(() => legendItems.value.reduce((sum, item) => sum + item.count, 0));
const chartOption = computed(() => buildDonutOption(positiveItems.value, palette.value));
const center = computed(() => summaryCenter(positiveItems.value));

watch([selectedMetricKey, month], () => void load());
onMounted(() => void load());
</script>

<style lang="scss" scoped>
.dashboard-control {
  width: 112px;
}

.dashboard-control--month {
  width: 132px;
}

.chart-empty {
  padding: 12px 0;
}

.donut-layout {
  display: flex;
  align-items: center;
  gap: 20px;
  min-height: 200px;
}

.donut-wrap {
  position: relative;
  flex: 0 0 46%;
  max-width: 220px;
  min-width: 150px;
}

.donut-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  pointer-events: none;

  strong {
    font-size: 22px;
    color: var(--app-text-title);
  }

  span {
    max-width: 96px;
    font-size: 12px;
    color: var(--app-text-muted);
    text-align: center;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.donut-legend {
  margin: 0;
  padding: 0;
  list-style: none;
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 200px;
  overflow: auto;
}

.donut-legend__item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
}

.donut-legend__dot {
  flex: 0 0 8px;
  width: 8px;
  height: 8px;
  border-radius: 50%;
}

.donut-legend__label {
  flex: 1;
  min-width: 0;
  color: var(--app-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.donut-legend__count {
  color: var(--app-text-title);
}

.donut-legend__percent {
  flex: 0 0 36px;
  text-align: right;
  color: var(--app-text-muted);
}

@media (max-width: 520px) {
  .donut-layout {
    flex-direction: column;
  }

  .donut-wrap {
    flex: none;
    width: 190px;
  }
}
</style>
