import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it, vi } from 'vitest';
import {
  creditActionAvailable, creditAmount, creditGrantBizStatusOptions, creditPercent, creditStatusLabel, creditStatusTone, remoteSummaryNotice
} from '../creditBusiness';
import { useCreditList } from '../useCreditList';
import { useDateRangeQuery } from '@/hooks/form/useDateRangeQuery';
import { IdempotentRequestIds } from '@/views/credit/payment/paymentBusiness';

const componentPath = (name: string) => new URL(`../components/${name}`, import.meta.url);

function compileSfc(file: URL) {
  const source = readFileSync(file, 'utf8');
  const { descriptor, errors } = parse(source, { filename: file.pathname });
  expect(errors).toEqual([]);
  expect(() => compileScript(descriptor, { id: file.pathname })).not.toThrow();
  if (descriptor.template) {
    expect(compileTemplate({ source: descriptor.template.content, filename: file.pathname, id: file.pathname }).errors).toEqual([]);
  }
  return source;
}

describe('credit 共享状态与脱敏展示', () => {
  it('金额、比率、状态映射稳定，成功率等未知状态不臆造', () => {
    expect(creditStatusLabel('UNKNOWN_CHANNEL')).toBe('UNKNOWN_CHANNEL');
    expect(creditStatusLabel('DRAFT')).toBe('草稿');
    expect(creditStatusLabel('PASS')).toBe('通过');
    expect(creditStatusTone('PASS')).toBe('success');
    expect(creditStatusLabel('PENDING_REVIEW')).toBe('待复核');
    expect(creditStatusTone('PENDING_REVIEW')).toBe('warning');
    expect(creditStatusLabel('REJECT')).toBe('拒绝');
    expect(creditStatusTone('REJECT')).toBe('danger');
    expect(creditStatusLabel('TECHNICAL_FAILURE')).toBe('技术失败');
    expect(creditStatusTone('TECHNICAL_FAILURE')).toBe('danger');
    expect(creditStatusLabel('POTENTIAL')).toBe('潜在');
    expect(creditStatusLabel('BLACKLIST')).toBe('黑名单');
    expect(creditStatusLabel('NORMAL')).toBe('正常');
    expect(creditStatusTone('SUCCESS')).toBe('success');
    expect(creditStatusTone('UNAVAILABLE')).toBe('danger');
    expect(creditStatusLabel('APPROVED_PENDING')).toBe('已核准待接受');
    expect(creditStatusLabel('PENDING_SIGN')).toBe('待签署');
    expect(creditStatusLabel('PENDING_STEP_UP')).toBe('待加验');
    expect(creditStatusLabel('DOWN_PAYMENT_PENDING')).toBe('首付调整核准');
    expect(creditStatusTone('APPROVED_PENDING')).toBe('warning');
    expect(creditStatusTone('PENDING_SIGN')).toBe('warning');
    expect(creditAmount(1000, 'MXN')).toContain('1,000.00');
    expect(creditPercent(0.165)).toBe('16.50%');
  });

  it('授信业务状态筛选项在旧字典缺失时补齐新流程状态，完整字典不重复', () => {
    const oldDict = [
      { value: 'APPLYING', label: '申请中', elTagType: 'primary', elTagClass: '' },
      { value: 'REJECTED', label: '已拒绝', elTagType: 'danger', elTagClass: '' },
      { value: 'EFFECTIVE', label: '已生效', elTagType: 'success', elTagClass: '' },
      { value: 'EXPIRED', label: '已到期', elTagType: 'warning', elTagClass: '' },
      { value: 'INVALID', label: '已失效', elTagType: 'info', elTagClass: '' }
    ];
    const merged = creditGrantBizStatusOptions(oldDict);
    expect(merged).toHaveLength(13);
    expect(merged.find(option => option.value === 'APPROVED_PENDING')).toMatchObject({ label: '已核准待接受', elTagType: 'warning' });
    expect(merged.find(option => option.value === 'PENDING_SIGN')).toMatchObject({ label: '待签署', elTagType: 'warning' });
    expect(merged.filter(option => option.value === 'APPLYING')).toHaveLength(1);
    expect(creditGrantBizStatusOptions(merged)).toBe(merged);
    expect(creditGrantBizStatusOptions(undefined)).toHaveLength(13);
  });

  it('跨服务不可用返回局部降级文案，不伪造风险/商城数据', () => {
    expect(remoteSummaryNotice({ source: 'risk', status: 'UNAVAILABLE' })).toContain('风险摘要暂不可用');
    expect(remoteSummaryNotice({ source: 'mall', status: 'UNAVAILABLE' })).toContain('商城订单摘要暂不可用');
    expect(remoteSummaryNotice({ source: 'risk', status: 'AVAILABLE' })).toBe('');
    expect(remoteSummaryNotice({ source: 'mall', status: 'NOT_FOUND' })).toContain('未查询到');
  });

  it('按钮权限在客户端按权限隐藏，服务端仍是最终边界', () => {
    expect(creditActionAvailable(['credit:grant:apply:approve'], 'credit:grant:apply:approve')).toBe(true);
    expect(creditActionAvailable(['credit:grant:apply:query'], 'credit:grant:apply:approve')).toBe(false);
    expect(creditActionAvailable(['*:*:*'], 'credit:collection:claim')).toBe(true);
  });
});

describe('credit 共享查询/日期范围/空态/降级/权限组件', () => {
  it('复用日期范围 hook 生成 params.beginTime/endTime，重置后清空', () => {
    const { dateRange, applyDateRange, resetDateRange } = useDateRangeQuery();
    dateRange.value = ['2026-12-01', '2026-12-20'];
    const query = applyDateRange({ pageNum: 1, pageSize: 10, params: {} });
    expect(query.params).toMatchObject({ beginTime: '2026-12-01', endTime: '2026-12-20' });
    resetDateRange();
    const reset = applyDateRange({ pageNum: 1, pageSize: 10, params: {} });
    expect(reset.params.beginTime).toBe('');
    expect(reset.params.endTime).toBe('');
  });

  it('共享列表查询把日期范围传给接口并回填 rows/total', async () => {
    const fetchList = vi.fn().mockResolvedValue({ data: { rows: [{ id: 1 }], total: 1 } });
    const list = useCreditList({
      initialQuery: { pageNum: 1, pageSize: 10, params: {} },
      fetchList: async (query: any) => fetchList(query)
    });
    list.dateRange.value = ['2026-12-01', '2026-12-20'];
    await list.getList();
    expect(fetchList).toHaveBeenCalledWith(expect.objectContaining({
      pageNum: 1, pageSize: 10, params: expect.objectContaining({ beginTime: '2026-12-01', endTime: '2026-12-20' })
    }));
    expect(list.list.value).toEqual([{ id: 1 }]);
    expect(list.total.value).toBe(1);
  });

  it('同一动作请求号重试复用、成功后清理', () => {
    const ids = new IdempotentRequestIds();
    const a = ids.get('approve:1', 'credit-grant');
    expect(ids.get('approve:1', 'credit-grant')).toBe(a);
    ids.clear('approve:1');
    expect(ids.get('approve:1', 'credit-grant')).not.toBe(a);
  });

  it('共享降级/空态/区块/状态组件 SFC 均可编译且实现对应行为', () => {
    const unavailable = compileSfc(componentPath('CreditUnavailable.vue'));
    expect(unavailable).toContain("summary?.status === 'UNAVAILABLE'");
    expect(unavailable).toContain('remoteSummaryNotice');
    const section = compileSfc(componentPath('CreditDetailSection.vue'));
    expect(section).toContain('<credit-empty-state v-if="empty"');
    expect(section).toContain('<slot v-else />');
    const empty = compileSfc(componentPath('CreditEmptyState.vue'));
    expect(empty).toContain('<el-empty');
    const status = compileSfc(componentPath('CreditStatusTag.vue'));
    expect(status).toContain('creditStatusTone');
    expect(status).toContain('creditStatusLabel');
  });
});
