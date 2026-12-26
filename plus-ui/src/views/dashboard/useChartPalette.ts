import { nextTick, ref, watch, type Ref } from 'vue';
import { useSettingsStore } from '@/store/modules/settings';
import { readChartPalette, type ChartPalette } from './chart';

/** 读取主题 CSS 变量并在明暗主题切换后重新计算图表配色。 */
export const useChartPalette = (): Ref<ChartPalette> => {
  const settings = useSettingsStore();
  const palette = ref<ChartPalette>(readChartPalette());
  watch(
    () => settings.dark,
    async () => {
      await nextTick();
      palette.value = readChartPalette();
    }
  );
  return palette;
};
