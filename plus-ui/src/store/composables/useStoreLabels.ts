import { useI18n } from 'vue-i18n';
import { storeLabelKey, type StoreLabelGroup } from '@/store/utils/labels';

export function useStoreLabels() {
  const { t, te } = useI18n();
  function codeLabel(group: StoreLabelGroup, code?: string): string {
    if (!code) return '';
    const key = storeLabelKey(group, code);
    return te(key) ? t(key) : code;
  }
  return { codeLabel };
}
