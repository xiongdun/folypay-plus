import type { InstallmentDraftSection } from './types';

const KEY = 'shopInstallmentUi';
const sections: InstallmentDraftSection[] = ['PERSONAL', 'ADDRESS', 'EMPLOYMENT', 'CONTACTS', 'BANK', 'DOCUMENTS', 'CONSENTS'];

interface InstallmentUiState {
  section: InstallmentDraftSection;
}

/** 仅保存当前编辑分区，不保存业务步骤、草稿内容、文件或验证完成标记。 */
export function readInstallmentUi(orderNo: string): InstallmentUiState {
  try {
    const all = JSON.parse(sessionStorage.getItem(KEY) || '{}') as Record<string, InstallmentUiState>;
    const value = all[orderNo];
    return { section: value && sections.includes(value.section) ? value.section : 'PERSONAL' };
  } catch {
    return { section: 'PERSONAL' };
  }
}

export function writeInstallmentUi(orderNo: string, state: InstallmentUiState): void {
  try {
    const all = JSON.parse(sessionStorage.getItem(KEY) || '{}') as Record<string, InstallmentUiState>;
    const next = { [orderNo]: { section: state.section } };
    sessionStorage.setItem(KEY, JSON.stringify(next));
  } catch {
    // 浏览器禁用存储时不影响服务端恢复。
  }
}

export function clearInstallmentUi(orderNo?: string): void {
  try {
    if (!orderNo) {
      sessionStorage.removeItem(KEY);
      return;
    }
    const all = JSON.parse(sessionStorage.getItem(KEY) || '{}') as Record<string, InstallmentUiState>;
    delete all[orderNo];
    sessionStorage.setItem(KEY, JSON.stringify(all));
  } catch {
    // 无需暴露存储异常。
  }
}
