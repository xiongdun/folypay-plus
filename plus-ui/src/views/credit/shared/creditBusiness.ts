import type { CreditRemoteSummaryVO } from '@/api/credit/common/types';

const STATUS_LABELS: Record<string, string> = {
  DRAFT: '草稿',
  ON_SHELF: '上架',
  OFF_SHELF: '下架',
  ARCHIVED: '归档',
  PENDING: '待处理',
  PROCESSING: '处理中',
  PENDING_REVIEW: '待复核',
  PASS: '通过',
  REJECT: '拒绝',
  TECHNICAL_FAILURE: '技术失败',
  SUCCESS: '成功',
  FAIL: '技术处理失败',
  CANCELED: '已撤销',
  APPLYING: '申请中',
  REJECTED: '已拒绝',
  APPROVED_PENDING: '已核准待接受',
  PENDING_SIGN: '待签署',
  PENDING_STEP_UP: '待加验',
  DELAYED: '延迟放款',
  TRIAL_PENDING: '低额试放',
  REDUCED_PENDING: '降额核准',
  SHORTENED_PENDING: '缩期核准',
  DOWN_PAYMENT_PENDING: '首付调整核准',
  EFFECTIVE: '已生效',
  EXPIRED: '已到期',
  INVALID: '已失效',
  POTENTIAL: '潜在',
  NORMAL: '正常',
  FROZEN: '冻结',
  BLACKLIST: '黑名单',
  CLOSED: '关闭',
  TO_DISBURSE: '待放款',
  DISBURSED: '已放款',
  REPAYING: '还款中',
  SETTLED: '已结清',
  TO_VERIFY: '待核销',
  VERIFIED: '已核销',
  OVERDUE: '逾期',
  PARTIAL: '部分还款',
  PAID: '已还清',
  NOT_DUE: '未到期',
  DUE: '待还款',
  OPEN: '待领取',
  ASSIGNED: '已领取',
  EXECUTED: '已执行',
  AVAILABLE: '可用',
  UNAVAILABLE: '暂不可用',
  NOT_FOUND: '无记录',
  NOT_APPLICABLE: '不适用',
  RECOVERED: '已恢复',
  RECOVERABLE: '可恢复',
  RECOVERING: '恢复中',
  MANUAL: '人工处理',
  MANUAL_REGISTERED: '人工登记（未调用渠道）',
  RISK_ACTION: '风险处置触发',
  WRITE_OFF: '核销恢复',
  NODE: '节点编排',
  APPROVAL: '人工审批',
  STATUS: '状态变更',
  LINE: '额度流水',
  PAYMENT: '支付交易',
  COLLECTION: '催收',
  RISK: '风险记录',
  CONTRACT: '合同',
  SCHEDULE: '还款计划'
};

/** 只用于状态标签展示；没有映射时回退原始编码，不臆造成功等业务标签。 */
export function creditStatusLabel(value?: string | null): string {
  if (value === null || value === undefined || value === '') return '-';
  return STATUS_LABELS[value] || value;
}

export function creditStatusTone(value?: string | null): 'success' | 'warning' | 'danger' | 'info' | 'primary' {
  if (!value) return 'info';
  if (['SUCCESS', 'PASS', 'EFFECTIVE', 'SETTLED', 'VERIFIED', 'PAID', 'NORMAL', 'AVAILABLE', 'EXECUTED', 'RECOVERED', 'ARCHIVED'].includes(value)) {
    return 'success';
  }
  if (['FAIL', 'REJECTED', 'REJECT', 'TECHNICAL_FAILURE', 'OVERDUE', 'UNAVAILABLE', 'DEAD'].includes(value)) return 'danger';
  if (['PROCESSING', 'APPLYING', 'PENDING', 'PENDING_REVIEW', 'TO_VERIFY', 'PARTIAL', 'DUE', 'FROZEN', 'OPEN', 'RECOVERING',
    'APPROVED_PENDING', 'PENDING_SIGN', 'PENDING_STEP_UP', 'DELAYED', 'TRIAL_PENDING', 'REDUCED_PENDING', 'SHORTENED_PENDING',
    'DOWN_PAYMENT_PENDING'].includes(value)) {
    return 'warning';
  }
  if (['ON_SHELF', 'ASSIGNED', 'DISBURSED', 'REPAYING'].includes(value)) return 'primary';
  return 'info';
}

const GRANT_BIZ_STATUS_CODES = [
  'APPLYING', 'REJECTED', 'APPROVED_PENDING', 'PENDING_SIGN', 'EFFECTIVE', 'EXPIRED', 'INVALID',
  'PENDING_STEP_UP', 'DELAYED', 'TRIAL_PENDING', 'REDUCED_PENDING', 'SHORTENED_PENDING', 'DOWN_PAYMENT_PENDING'
];

/** 授信业务状态筛选兜底：旧字典缺少新流程状态时补齐，保证列表标签与筛选项一致。 */
export function creditGrantBizStatusOptions(options?: DictDataOption[] | null): DictDataOption[] {
  const current = Array.isArray(options) ? options : [];
  const missing = GRANT_BIZ_STATUS_CODES
    .filter(code => !current.some(option => String(option.value) === code))
    .map(code => ({
      value: code,
      label: creditStatusLabel(code),
      elTagType: creditStatusTone(code),
      elTagClass: ''
    }));
  return missing.length ? [...current, ...missing] : current;
}

/** 页面按钮可用性判断；服务端仍以 Sa-Token 权限为最终边界。 */
export function creditActionAvailable(permissions: string[], permission: string): boolean {
  if (!permission) return false;
  return permissions.includes('*:*:*') || permissions.includes(permission);
}

/** 跨服务摘要不可用时不显示伪造数据，仅返回用户可理解的局部降级文案。 */
export function remoteSummaryNotice(summary?: CreditRemoteSummaryVO | null): string {
  if (!summary) return '';
  if (summary.status === 'UNAVAILABLE') {
    return summary.source === 'mall' ? '商城订单摘要暂不可用，信贷主数据仍可查看' : '风险摘要暂不可用，信贷主数据仍可查看';
  }
  if (summary.status === 'NOT_FOUND') return '未查询到关联摘要记录';
  if (summary.status === 'NOT_APPLICABLE') return '该业务无关联商城订单';
  return '';
}

export function creditAmount(value?: number | string | null, currency?: string): string {
  if (value === null || value === undefined || value === '') return '-';
  const amount = typeof value === 'number' ? value : Number(value);
  if (!Number.isFinite(amount)) return `${value}${currency ? ' ' + currency : ''}`;
  return `${amount.toLocaleString('es-MX', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}${currency ? ' ' + currency : ''}`;
}

export function creditPercent(value?: number | string | null): string {
  if (value === null || value === undefined || value === '') return '-';
  const rate = Number(value);
  return Number.isFinite(rate) ? `${(rate * 100).toFixed(2)}%` : String(value);
}
