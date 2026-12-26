<template>
  <DashboardCard title="业务状态">
    <div class="status-grid" :class="{ 'status-grid--single': visiblePanels.length === 1 }">
      <section v-if="showCredit" class="status-panel">
        <h3 class="status-panel__title">信贷业务状态</h3>
        <DashboardState
          :loading="creditLoading"
          :error="creditError"
          error-text="信贷状态加载失败"
          :rows="4"
          @retry="loadCredit"
        >
          <ul class="status-bars">
            <li v-for="item in creditBars" :key="item.code" class="status-bars__item">
              <div class="status-bars__head">
                <span class="status-bars__label">{{ item.label }}</span>
                <strong class="status-bars__count">{{ item.count }}</strong>
              </div>
              <div class="status-bars__track">
                <span
                  class="status-bars__fill"
                  :style="{ width: `${item.percent}%`, background: item.color }"
                />
              </div>
            </li>
          </ul>
        </DashboardState>
      </section>

      <section v-if="showRisk" class="status-panel">
        <h3 class="status-panel__title">风险决策结果</h3>
        <DashboardState
          :loading="riskLoading"
          :error="riskError"
          error-text="风险决策加载失败"
          :rows="4"
          @retry="loadRisk"
        >
          <div v-if="riskTotal === 0" class="status-empty">
            <el-empty description="暂无风险决策数据" :image-size="60" />
          </div>
          <div v-else class="donut-layout">
            <div class="donut-wrap">
              <EChart :option="riskOption" height="180px" />
              <div class="donut-center">
                <strong>{{ riskCenter.value }}</strong>
                <span>{{ riskCenter.label }}</span>
              </div>
            </div>
            <ul class="donut-legend">
              <li v-for="item in riskItems" :key="item.code" class="donut-legend__item">
                <span class="donut-legend__dot" :style="{ background: item.color }" />
                <span class="donut-legend__label">{{ item.label }}</span>
                <strong class="donut-legend__count">{{ item.count }}</strong>
                <span class="donut-legend__percent">{{ percentLabel(item.count, riskTotal) }}</span>
              </li>
            </ul>
          </div>
        </DashboardState>
      </section>
    </div>
  </DashboardCard>
</template>

<script setup lang="ts">
import { getCreditLoanDashboard, getRiskDecisionDashboard } from '@/api/dashboard';
import type { DashboardCountItem } from '@/api/dashboard/types';
import { useUserStore } from '@/store/modules/user';
import {
  buildDonutOption,
  colorForIndex,
  percentLabel,
  summaryCenter,
  type ChartDatum
} from '../chart';
import { hasPermission } from '../permissions';
import { useChartPalette } from '../useChartPalette';
import DashboardCard from './DashboardCard.vue';
import DashboardState from './DashboardState.vue';
import EChart from './EChart.vue';

interface StatusBarItem {
  code: string;
  label: string;
  count: number;
  percent: number;
  color: string;
}

const RISK_RESULT_COLORS: Record<string, string> = {
  PASS: '#22c55e',
  REJECT: '#ef4444',
  MANUAL: '#f59e0b',
  SUPPLEMENT: '#8b5cf6'
};

const userStore = useUserStore();
const palette = useChartPalette();
const permissionCtx = computed(() => ({ permissions: userStore.permissions, roles: userStore.roles }));

const showCredit = computed(() => hasPermission(permissionCtx.value, 'credit:loan:apply:list'));
const showRisk = computed(() => hasPermission(permissionCtx.value, 'risk:decision:list'));
const visiblePanels = computed(() => [
  showCredit.value ? 'credit' : '',
  showRisk.value ? 'risk' : ''
].filter(Boolean));

const creditLoading = ref(false);
const creditError = ref(false);
const creditItems = ref<DashboardCountItem[]>([]);

const creditBars = computed<StatusBarItem[]>(() => {
  const maxCount = Math.max(...creditItems.value.map(item => item.count), 0);
  return creditItems.value.map((item, index) => {
    const percent = maxCount > 0 && item.count > 0 ? Math.max(4, Math.round((item.count / maxCount) * 100)) : 0;
    return {
      code: item.code,
      label: item.label,
      count: item.count,
      percent,
      color: colorForIndex(index)
    };
  });
});

const loadCredit = async () => {
  creditLoading.value = true;
  creditError.value = false;
  try {
    const response = await getCreditLoanDashboard({});
    creditItems.value = response.data?.statusCounts || [];
  } catch {
    creditError.value = true;
  } finally {
    creditLoading.value = false;
  }
};

const riskLoading = ref(false);
const riskError = ref(false);
const riskResultItems = ref<DashboardCountItem[]>([]);

const riskItems = computed(() => {
  return riskResultItems.value.map((item, index) => ({
    ...item,
    color: RISK_RESULT_COLORS[item.code] || colorForIndex(index)
  }));
});

const riskTotal = computed(() => riskItems.value.reduce((sum, item) => sum + item.count, 0));

const riskPositiveItems = computed<ChartDatum[]>(() => {
  return riskItems.value
    .filter(item => item.count > 0)
    .map(item => ({ code: item.code, label: item.label, count: item.count, color: item.color }));
});

const riskOption = computed(() => buildDonutOption(riskPositiveItems.value, palette.value));
const riskCenter = computed(() => summaryCenter(riskPositiveItems.value));

const loadRisk = async () => {
  riskLoading.value = true;
  riskError.value = false;
  try {
    const response = await getRiskDecisionDashboard({});
    riskResultItems.value = response.data?.resultCounts || [];
  } catch {
    riskError.value = true;
  } finally {
    riskLoading.value = false;
  }
};

onMounted(() => {
  if (showCredit.value) {
    void loadCredit();
  }
  if (showRisk.value) {
    void loadRisk();
  }
});
</script>

<style lang="scss" scoped>
.status-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.status-grid--single {
  grid-template-columns: 1fr;
}

.status-panel {
  padding: 16px;
  border-radius: 16px;
  border: 1px solid var(--app-surface-border);
  background: var(--app-elevated-soft-bg);
  min-width: 0;
}

.status-panel__title {
  margin: 0 0 14px;
  font-size: 14px;
  font-weight: 600;
  color: var(--app-text-title);
}

.status-bars {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 12px;
  max-height: 210px;
  overflow: auto;
}

.status-bars__item {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.status-bars__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.status-bars__label {
  font-size: 13px;
  color: var(--app-text-muted);
}

.status-bars__count {
  font-size: 14px;
  color: var(--app-text-title);
}

.status-bars__track {
  height: 6px;
  border-radius: 999px;
  background: var(--app-surface-border);
  overflow: hidden;
}

.status-bars__fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  transition: width 0.3s ease;
}

.donut-layout {
  display: flex;
  align-items: center;
  gap: 16px;
  min-height: 180px;
}

.donut-wrap {
  position: relative;
  flex: 0 0 46%;
  max-width: 190px;
  min-width: 140px;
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
    font-size: 20px;
    color: var(--app-text-title);
  }

  span {
    max-width: 84px;
    font-size: 11px;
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

.status-empty {
  padding: 8px 0;
}

@media (max-width: 900px) {
  .status-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 480px) {
  .donut-layout {
    flex-direction: column;
  }

  .donut-wrap {
    flex: none;
    width: 170px;
  }
}
</style>
