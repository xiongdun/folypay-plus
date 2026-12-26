<template>
  <DashboardCard title="每日业务趋势">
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
        v-model="beginDate"
        type="date"
        value-format="YYYY-MM-DD"
        format="YYYY-MM-DD"
        size="small"
        placeholder="开始日期"
        :clearable="false"
        :disabled-date="disabledBeginDate"
        class="dashboard-control dashboard-control--date"
        @change="handleRangeChange"
      />
      <span class="dashboard-control__sep">至</span>
      <el-date-picker
        v-model="endDate"
        type="date"
        value-format="YYYY-MM-DD"
        format="YYYY-MM-DD"
        size="small"
        placeholder="结束日期"
        :clearable="false"
        :disabled-date="disabledEndDate"
        class="dashboard-control dashboard-control--date"
        @change="handleRangeChange"
      />
    </template>

    <DashboardState
      :loading="loading"
      :error="error"
      error-text="每日趋势加载失败"
      :rows="5"
      @retry="load"
    >
      <div v-if="total === 0" class="chart-empty">
        <el-empty description="所选日期区间暂无业务数据" :image-size="64" />
      </div>
      <EChart v-else :option="chartOption" height="220px" />
    </DashboardState>
  </DashboardCard>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus';
import type { DashboardDailyItem } from '@/api/dashboard/types';
import { useUserStore } from '@/store/modules/user';
import {
  buildBarOption,
  defaultTrendRange,
  isTrendDateDisabled,
  normalizeTrendRange
} from '../chart';
import { CHART_METRICS } from '../config';
import { loadMetricDashboard } from '../metrics';
import { filterByPermission } from '../permissions';
import { useChartPalette } from '../useChartPalette';
import DashboardCard from './DashboardCard.vue';
import DashboardState from './DashboardState.vue';
import EChart from './EChart.vue';

const userStore = useUserStore();
const palette = useChartPalette();
const permissionCtx = computed(() => ({ permissions: userStore.permissions, roles: userStore.roles }));
const availableMetrics = computed(() => filterByPermission(CHART_METRICS, permissionCtx.value));

const selectedMetricKey = ref(availableMetrics.value[0]?.key || '');
const selectedMetric = computed(() => availableMetrics.value.find(metric => metric.key === selectedMetricKey.value));

const initialRange = defaultTrendRange();
const beginDate = ref(initialRange.beginDate);
const endDate = ref(initialRange.endDate);

const loading = ref(false);
const error = ref(false);
const daily = ref<DashboardDailyItem[]>([]);

const load = async () => {
  const metric = selectedMetric.value;
  if (!metric) {
    return;
  }
  loading.value = true;
  error.value = false;
  try {
    const data = await loadMetricDashboard(metric, {
      beginDate: beginDate.value,
      endDate: endDate.value
    });
    daily.value = data.dailyTrend;
  } catch {
    error.value = true;
  } finally {
    loading.value = false;
  }
};

const disabledBeginDate = (value: Date) => isTrendDateDisabled(value, beginDate.value, endDate.value, 'begin');
const disabledEndDate = (value: Date) => isTrendDateDisabled(value, beginDate.value, endDate.value, 'end');

const handleRangeChange = () => {
  const result = normalizeTrendRange(beginDate.value, endDate.value);
  if (result.adjusted && result.message) {
    ElMessage.warning(result.message);
  }
  beginDate.value = result.beginDate;
  endDate.value = result.endDate;
};

const total = computed(() => daily.value.reduce((sum, item) => sum + item.count, 0));
const chartOption = computed(() => buildBarOption(daily.value, palette.value));

watch([selectedMetricKey, beginDate, endDate], () => void load());
onMounted(() => void load());
</script>

<style lang="scss" scoped>
.dashboard-control {
  width: 112px;
}

.dashboard-control--date {
  width: 128px;
}

.dashboard-control__sep {
  font-size: 12px;
  color: var(--app-text-muted);
}

.chart-empty {
  padding: 12px 0;
}

@media (max-width: 640px) {
  .dashboard-control,
  .dashboard-control--date {
    width: 100%;
  }
}
</style>
