<template>
  <div ref="container" class="dashboard-echart" :style="{ height: height || '220px' }" />
</template>

<script setup lang="ts">
import { BarChart, PieChart } from 'echarts/charts';
import { GridComponent, TooltipComponent } from 'echarts/components';
import { init, use, type ECharts } from 'echarts/core';
import { CanvasRenderer } from 'echarts/renderers';

use([PieChart, BarChart, TooltipComponent, GridComponent, CanvasRenderer]);

const props = defineProps<{
  option: Record<string, unknown>;
  height?: string;
}>();

const container = ref<HTMLDivElement>();
let chart: ECharts | undefined;
let resizeObserver: ResizeObserver | undefined;

const render = () => {
  if (chart && props.option) {
    chart.setOption(props.option, { notMerge: true });
  }
};

onMounted(() => {
  if (!container.value) {
    return;
  }
  chart = init(container.value);
  render();
  resizeObserver = new ResizeObserver(() => chart?.resize());
  resizeObserver.observe(container.value);
});

watch(
  () => props.option,
  () => render(),
  { deep: true }
);

onBeforeUnmount(() => {
  resizeObserver?.disconnect();
  resizeObserver = undefined;
  chart?.dispose();
  chart = undefined;
});
</script>

<style lang="scss" scoped>
.dashboard-echart {
  width: 100%;
  min-height: 160px;
}
</style>
