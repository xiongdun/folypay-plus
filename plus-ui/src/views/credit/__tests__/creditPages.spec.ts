import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import { manualReviewStatusLabel, postingStatusLabel } from '../payment/paymentBusiness';

const pages = [
  'product/index.vue',
  'customer/index.vue',
  'customer/detail.vue',
  'intake/index.vue',
  'intake/detail.vue',
  'grant/index.vue',
  'grant/detail.vue',
  'line/index.vue',
  'line/detail.vue',
  'loan/index.vue',
  'loan/detail.vue',
  'repayment/index.vue',
  'repayment/detail.vue',
  'collection/index.vue',
  'collection/detail.vue',
  'audit/index.vue',
  'product-risk/index.vue',
  'verification/index.vue'
];

function readPage(path: string) {
  return readFileSync(fileURLToPath(new URL(`../${path}`, import.meta.url)), 'utf8');
}

describe('credit 管理页面静态与交互契约', () => {
  it('所有页面 SFC 可编译，并保留共享空态/降级组件使用', () => {
    for (const page of pages) {
      const source = readPage(page);
      const { descriptor, errors } = parse(source, { filename: page });
      expect(errors, page).toEqual([]);
      expect(() => compileScript(descriptor, { id: page }), page).not.toThrow();
      if (descriptor.template) {
        expect(compileTemplate({ source: descriptor.template.content, filename: page, id: page }).errors, page).toEqual([]);
      }
      expect(source, page).toContain('<script setup lang="ts">');
    }
    expect(readPage('grant/detail.vue')).toContain('<credit-unavailable');
    expect(readPage('loan/detail.vue')).toContain('<credit-unavailable');
  });

  it('动作按钮使用 v-hasPermi 隐藏，关键权限覆盖读/敏感/审批/额度/资金恢复/催收/审计', () => {
    const all = pages.map(readPage).join('\n');
    for (const permission of [
      'credit:product:add', 'credit:product:edit', 'credit:product:archive',
      'credit:customer:query', 'credit:customer:sensitive',
      'credit:intake:raw', 'credit:intake:recover',
      'credit:grant:apply:approve', 'credit:grant:apply:override:request', 'credit:grant:apply:override:review',
      'credit:grant:line:query', 'credit:grant:line:adjust:request', 'credit:grant:line:adjust:review',
      'credit:grant:line:freeze', 'credit:grant:line:unfreeze',
      'credit:loan:apply:approve', 'credit:loan:apply:disburse',
      'credit:repay:apply:deduct', 'credit:repay:apply:verify',
      'credit:collection:claim', 'credit:collection:assign', 'credit:collection:add', 'credit:collection:attachment',
      'credit:audit:evidence', 'credit:product-risk:add', 'credit:product-risk:approve',
      'credit:product-risk:activate', 'credit:verification:list', 'credit:verification:review',
      'credit:verification:cancel', 'credit:collection:strategy', 'credit:collection:reassign',
      'credit:collection:promise'
    ]) {
      expect(all, permission).toContain(permission);
    }
    expect(all.match(/v-hasPermi/g)?.length || 0).toBeGreaterThan(30);
  });

  it('没有强制成功/强制放行按钮，也不直接调用通用状态更新', () => {
    const all = pages.map(readPage).join('\n');
    const buttonTexts = [...all.matchAll(/<el-button\b[^>]*>([\s\S]*?)<\/el-button>/g)]
      .map(match => match[1].replace(/<[^>]+>/g, '').trim());
    expect(buttonTexts.length).toBeGreaterThan(40);
    for (const text of buttonTexts) {
      expect(text).not.toMatch(/强制(成功|放行|平账)|force\s*success/i);
    }
    const handlers = [...all.matchAll(/@click="([^"]+)"/g)].map(match => match[1]).join('\n');
    expect(handlers).not.toMatch(/forceSuccess|force-success|markSuccess|updateStatus|setStatus/i);
    expect(all).not.toMatch(/\/credit\/.*(?:updateStatus|forceSuccess)/);
    expect(readPage('loan/detail.vue')).toContain('不提供普通强制成功按钮');
  });

  it('页面操作后回查详情/列表，并复用幂等 requestId', () => {
    for (const page of ['grant/detail.vue', 'line/detail.vue', 'loan/detail.vue', 'intake/detail.vue', 'collection/detail.vue']) {
      const source = readPage(page);
      expect(source, page).toContain('IdempotentRequestIds');
      expect(source, page).toContain('requestIds.get');
      expect(source, page).toContain('load()');
    }
    expect(readPage('repayment/detail.vue')).toContain('reloadAfterAction()');
    expect(readPage('repayment/detail.vue')).toContain('load()');
    expect(readPage('product/index.vue')).toContain('IdempotentRequestIds');
    expect(readPage('product/index.vue')).toContain('requestIds.get');
    expect(readPage('product/index.vue')).toContain('getCreditProduct');
    expect(readPage('grant/detail.vue')).toContain('decideCreditGrantOverride');
    expect(readPage('line/detail.vue')).toContain('decideCreditLineAdjust');
  });

  it('客户敏感区/进件原始报文/审计证据按独立权限懒加载', () => {
    const customer = readPage('customer/detail.vue');
    expect(customer).toContain("getCreditCustomerSensitive");
    expect(customer).toContain("v-hasPermi=\"['credit:customer:sensitive']\"");
    expect(customer).toContain('sensitiveVisible');
    expect(customer).toContain('detail.snapshot.clabe || detail.banks[0]?.clabe');
    expect(customer).toContain('effectiveMonthlyIncome(item)');
    expect(customer).toContain("row.bankName || row.bankCode || '-'");
    expect(customer).toContain('prop="customerName"');
    const intake = readPage('intake/detail.vue');
    expect(intake).toContain('getCreditIntakeRaw');
    expect(intake).toContain("v-hasPermi=\"['credit:intake:raw']\"");
    const audit = readPage('audit/index.vue');
    expect(audit).toContain('getCreditRiskEvidence');
    expect(audit).toContain("v-hasPermi=\"['credit:audit:evidence']\"");
  });

  it('客户运营列表客户状态使用 customer_biz_status 字典展示中文标签', () => {
    const customer = readPage('customer/index.vue');
    expect(customer).toContain("useDict('customer_biz_status')");
    expect(customer).toContain('<dict-tag :options="customer_biz_status" :value="row.bizStatus" />');
  });

  it('授信与进件运营列表的业务状态筛选项复用兜底状态并展示中文标签', () => {
    for (const page of ['grant/index.vue', 'intake/index.vue']) {
      const source = readPage(page);
      expect(source, page).toContain('creditGrantBizStatusOptions');
      expect(source, page).toContain('v-for="item in bizStatusOptions"');
      expect(source, page).toContain('<credit-status-tag :value="row.bizStatus" />');
    }
  });

  it('进件运营列表在客户ID后展示脱敏姓名', () => {
    const intake = readPage('intake/index.vue');
    const customerId = intake.indexOf('<el-table-column label="客户ID" prop="customerId"');
    const customerName = intake.indexOf('<el-table-column label="姓名" prop="customerName"');
    const productId = intake.indexOf('<el-table-column label="产品ID" prop="productId"');
    expect(customerId).toBeGreaterThan(-1);
    expect(customerName).toBeGreaterThan(customerId);
    expect(customerName).toBeLessThan(productId);
    expect(intake).toContain('prop="customerName" min-width="120" show-overflow-tooltip');
  });

  it('还款列表点击详情跳转独立详情页而非弹框', () => {
    const index = readPage('repayment/index.vue');
    expect(index).toContain("name: 'CreditRepayDetail', params: { repayApplyId: String(row.repayApplyId) }");
    expect(index).not.toContain('<el-dialog');
    expect(index).not.toContain('getCreditRepay');
    const detail = readPage('repayment/detail.vue');
    expect(detail).toContain('useRoute()');
    expect(detail).toContain('getCreditRepay(String(route.params.repayApplyId))');
    expect(detail).toContain('<el-page-header title="返回还款列表"');
  });

  it('还款与借据详情展示本地入账错误摘要', () => {
    expect(readPage('loan/detail.vue')).toContain('row.postingError');
    expect(readPage('repayment/detail.vue')).toContain('row.postingError');
  });

  it('还款详情支持未扣款申请作废、支付流水原交易恢复与按业务单号跳转查单', () => {
    const page = readPage('repayment/detail.vue');
    for (const token of [
      'cancelCreditRepay', '作废申请', 'canCancelApply', 'postingFailureMessage',
      'retryPaymentOrderPosting', 'recoverPaymentOrder', '重试本地联动', '查单恢复',
      'manualReviewStatusLabel', 'manualReviewReason', '人工核对',
      "query: businessNo ? { businessNo } : {}"
    ]) {
      expect(page).toContain(token);
    }
  });

  it('还款详情区分人工核对与实际入账核销成功', () => {
    const page = readPage('repayment/detail.vue');
    expect(page).toContain('manualReviewStatusLabel(row.manualReviewStatus)');
    expect(page).toContain('row.manualReviewReason');
    expect(page).toContain('row.postingError');
    expect(page).toContain('retryPaymentOrderPosting');
    expect(page).toContain('recoverPaymentOrder');
    expect(manualReviewStatusLabel('RESOLVED')).toContain('人工核对');
    expect(manualReviewStatusLabel('RESOLVED')).not.toMatch(/已入账|已核销/);
    expect(postingStatusLabel('POSTED')).toBe('已入账/已核销');
  });

  it('催收页面明确人工登记不等同供应商发送成功', () => {
    const collection = readPage('collection/detail.vue') + readPage('collection/index.vue');
    expect(collection).toContain('人工登记');
    expect(collection).toContain('未调用真实渠道');
    expect(collection).toContain('不调用供应商发送');
    expect(collection).not.toContain('供应商发送成功回执已生成');
  });

  it('详情隐藏路由使用完整参数路径，刷新列表时不会被同路径 Layout 路由遮蔽', () => {
    const router = readFileSync(fileURLToPath(new URL('../../../router/index.ts', import.meta.url)), 'utf8');
    for (const [path, param] of [
      ['customer', 'snapshotId'],
      ['intake', 'applyId'],
      ['grant', 'applyId'],
      ['line', 'lineId'],
      ['loan', 'loanApplyId'],
      ['repayment', 'repayApplyId'],
      ['collection', 'loanContractId']
    ]) {
      expect(router).toContain(`path: '/credit/${path}/:${param}'`);
      expect(router).not.toContain(`path: '/credit/${path}',`);
    }
  });
});


describe('credit 风控增强页面契约', () => {
  it('产品风险配置覆盖版本化保存、提交、审批、拒绝与回滚', () => {
    const page = readPage('product-risk/index.vue');
    for (const token of [
      'listCreditProductRiskConfig', 'createCreditProductRiskConfig', 'updateCreditProductRiskConfig',
      'submitCreditProductRiskConfig', 'approveCreditProductRiskConfig', 'rejectCreditProductRiskConfig',
      'rollbackCreditProductRiskConfig', 'riskGradeRatesJson', 'termOptionsJson', 'autoEffectiveFlag',
      'credit:product-risk:activate'
    ]) {
      expect(page).toContain(token);
    }
  });

  it('加验状态页面使用真实状态与人工复核，不提供默认通过', () => {
    const page = readPage('verification/index.vue');
    for (const token of [
      'listCreditStepUps', 'getCreditApplyVerifications', 'reviewCreditStepUp', 'cancelCreditStepUp',
      'PENDING_REVIEW', 'stepUpStatus', 'credit:verification:query', '不默认通过'
    ]) {
      expect(page).toContain(token);
    }
  });

  it('催收页面覆盖分案策略、绩效下钻、结构化催记、承诺跟踪与重分配', () => {
    const index = readPage('collection/index.vue');
    for (const token of [
      'listCreditCollectionStrategies', 'saveCreditCollectionStrategy', 'activateCreditCollectionStrategy',
      'listCollectionPerformance', 'drillDownCollectionPerformance', 'credit:collection:strategy'
    ]) {
      expect(index).toContain(token);
    }
    const detail = readPage('collection/detail.vue');
    for (const token of [
      'submitStructuredCollectionRecord', 'listCreditCollectionPromises', 'createCreditCollectionPromise',
      'markCreditCollectionPromiseKept', 'cancelCreditCollectionPromise', 'listCreditCollectionAssignments',
      'reassignCreditCollectionCase', 'contactIdentity', 'credit:collection:promise',
      'credit:collection:reassign', 'IdempotentRequestIds', 'requestIds.get', 'load()'
    ]) {
      expect(detail).toContain(token);
    }
  });

  it('额度详情展示风险决策额度调整查询但不直接改余额', () => {
    const page = readPage('line/detail.vue');
    expect(page).toContain('getCreditLineLimitAdjust');
    expect(page).toContain('queryLimitAdjustResult');
    expect(page).not.toMatch(/forceSuccess|markSuccess/);
  });

  it('路由权限映射覆盖新增页面与详情回退权限', () => {
    const router = readFileSync(fileURLToPath(new URL('../../../router/index.ts', import.meta.url)), 'utf8');
    for (const token of ['risk:fraud:query', 'risk:blacklist:query', 'credit:collection:reassign', 'credit:collection:promise']) {
      expect(router).toContain(token);
    }
  });
});
