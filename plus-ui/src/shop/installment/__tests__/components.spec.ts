import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import { installmentEn, installmentEs, installmentZh } from '../i18n';
import { DEFAULT_SHOP_LANG } from '@/shop/constants';

const root = fileURLToPath(new URL('..', import.meta.url));
function collect(directory: string, extension: string): string[] {
  return readdirSync(directory).flatMap(name => {
    const path = join(directory, name);
    if (name === '__tests__') return [];
    return statSync(path).isDirectory() ? collect(path, extension) : path.endsWith(extension) ? [path] : [];
  });
}
const vueFiles = collect(root, '.vue');
const tsFiles = collect(root, '.ts');
const read = (path: string) => readFileSync(path, 'utf8');

function keyPaths(value: object, prefix = ''): string[] {
  return Object.entries(value).flatMap(([key, nested]) => {
    const path = prefix ? `${prefix}.${key}` : key;
    return nested && typeof nested === 'object' ? keyPaths(nested as object, path) : [path];
  });
}

describe('分期 Vue SFC 编译与业务安全契约', () => {
  it.each(vueFiles)('%s 的 script setup TypeScript 和模板可编译', filename => {
    const source = read(filename);
    const { descriptor, errors } = parse(source, { filename });
    expect(errors).toEqual([]);
    expect(descriptor.scriptSetup?.lang).toBe('ts');
    const id = `installment-${filename.replace(/[^a-zA-Z0-9]/g, '-')}`;
    expect(() => compileScript(descriptor, { id })).not.toThrow();
    if (descriptor.template) expect(compileTemplate({ source: descriptor.template.content, filename, id }).errors).toEqual([]);
  });

  it('页面覆盖全部风险、验证、方案、合同和进度状态', () => {
    const source = [...vueFiles, ...tsFiles].map(read).join('\n');
    for (const token of ['PENDING_REVIEW', 'TECHNICAL_FAILURE', 'SUPPLEMENT', 'DISBURSEMENT', 'REPAYMENT', 'REVISE_CONTRACT', 'REVISION_PENDING', 'revisionRequestId', 'contractStatus', 'planVersion', 'requiredSupplements', 'dueTime', 'expired', 'submitInstallmentSupplement', 'recoverSupplement', 'ocrFields']) {
      expect(source).toContain(token);
    }
    expect(source).toContain('isPaymentConfirmed');
    expect(source).toContain('isVerificationSuccess');
  });

  it('金额拆分与受控上传字段完整，不使用公开 fileUrl 猜测上传成功', () => {
    const details = read(join(root, 'components/PlanDetails.vue'));
    for (const token of ['plan.amount', 'plan.term', 'plan.interestRate', 'plan.feeAmount', 'plan.taxAmount', 'plan.totalAmount', 'repaymentPreview']) expect(details).toContain(token);
    const upload = read(join(root, 'components/DocumentUpload.vue'));
    expect(upload).toContain('accept="image/jpeg,image/png,image/webp');
    expect(upload).toContain('prepareInstallmentImage');
    expect(upload).toContain('store.uploadDocument');
  });

  it('分期代码不输出敏感日志、不请求后台用户或菜单、不调用虚构 REST', () => {
    const source = [...vueFiles, ...tsFiles].map(read).join('\n');
    for (const forbidden of ['console.', 'analytics', 'getInfo(', 'getRouters', '/identity/provider', '/submit/']) expect(source).not.toContain(forbidden);
    const uiStorage = read(join(root, 'uiStorage.ts'));
    for (const sensitive of ['customerInfo', 'curp', 'fileUrl', 'verification', 'currentStep', 'token', 'document']) expect(uiStorage).not.toContain(sensitive);
  });

  it('借据信息区块展示借据摘要并复用服务端还款计划', () => {
    const panel = read(join(root, 'components/ProgressPanel.vue'));
    const parsed = parse(panel, { filename: 'ProgressPanel.vue' });
    expect(parsed.errors).toEqual([]);
    expect(() => compileScript(parsed.descriptor, { id: 'progress-panel' })).not.toThrow();
    if (parsed.descriptor.template) {
      expect(compileTemplate({ source: parsed.descriptor.template.content, filename: 'ProgressPanel.vue', id: 'progress-panel' }).errors).toEqual([]);
    }
    for (const token of [
      'progress.loanSummary', 'progress.billNo', 'progress.loanStatus', 'progress.loanPrincipal', 'progress.loanTerm',
      'progress.annualRate', 'progress.catRate', 'progress.repayMethod', 'progress.disburseTime',
      'progress.totalInterest', 'progress.totalTax', 'progress.totalAmount',
      "codeLabel('installmentLoanStatus'", "codeLabel('installmentRepayMethod'",
      'store.repaymentPlan?.principal', 'store.repaymentPlan?.loanTerm', 'store.repaymentPlan?.interestRate',
      'store.repaymentPlan?.repayMethod', 'store.repaymentPlan?.disburseTime', 'store.repaymentPlan?.totalAmount',
      'store.repaymentPlan?.schedules'
    ]) expect(panel).toContain(token);
    for (const locale of [installmentEs, installmentEn, installmentZh]) {
      for (const key of ['loanSummary', 'loanStatus', 'loanPrincipal', 'loanTerm', 'annualRate', 'repayMethod', 'disburseTime', 'totalInterest', 'totalTax', 'totalAmount']) {
        expect(locale.progress[key]).toBeTruthy();
      }
      for (const method of ['EQUAL_INSTALLMENT', 'EQUAL_PRINCIPAL', 'INTEREST_FIRST', 'DAILY']) {
        expect(locale.labels.repayMethod[method]).toBeTruthy();
      }
      for (const status of ['EFFECTIVE', 'REPAYING', 'SETTLED', 'EARLY_SETTLED', 'OVERDUE', 'TERMINATED', 'NOT_DISBURSED', 'DISBURSING']) {
        expect(locale.labels.loanStatus[status]).toBeTruthy();
      }
      for (const hint of ['credit', 'process', 'repayment', 'journey']) expect(locale.listHint[hint]).toBeTruthy();
    }
    const journey = read(join(root, 'views/journey.vue'));
    expect(journey).toContain('<PaymentPanel />');
    expect(journey).toContain('<ProgressPanel />');
  });

  it('旧旅程和购买流程授信页共用同一七阶段展示组件', () => {
    const progress = read(join(root, 'components/InstallmentProgress.vue'));
    const header = read(join(root, 'components/JourneyHeader.vue'));
    const credit = read(fileURLToPath(new URL('../../purchase/views/credit.vue', import.meta.url)));

    expect(progress).toContain('INSTALLMENT_STEPS');
    expect(progress).toContain("aria-current=\"item === currentStage ? 'step' : undefined\"");
    expect(progress).toContain('is-before');
    expect(progress).toContain('is-current');
    expect(progress).toContain("item === 'RESULT' && resultTarget ? RouterLink : 'div'");
    expect(progress).toContain('resultTarget');
    expect(header).toContain("import InstallmentProgress from './InstallmentProgress.vue'");
    expect(header).toContain('journey.progressStage ?? journey.currentStep');
    expect(header).toContain("journey.progressStage === 'RESULT'");
    expect(header).not.toContain('journey-header__steps');
    expect(credit).toContain("import InstallmentProgress from '@/shop/installment/components/InstallmentProgress.vue'");
    expect(credit).toContain('journey.progressStage ?? journey.currentStep');
    expect(credit).toContain("journey.value?.progressStage === 'RESULT'");
  });

  it('移动端与桌面使用可收缩网格、44px 目标和仅鼠标 hover', () => {
    const theme = read(fileURLToPath(new URL('../../styles/theme.scss', import.meta.url)));
    expect(theme).toContain('--shop-touch-min-height: 44px');
    expect(theme).toContain('@media (hover: hover) and (pointer: fine)');
    expect(theme).toContain('.shop-select-popper');
    expect(theme).toContain('.shop-confirm-box');
    const pages = vueFiles.map(read).join('\n');
    expect(pages).toContain('@media (max-width: 480px)');
    expect(pages).toContain('minmax(0, 1fr)');
    expect(pages).toContain('overflow-x: clip');
    expect(pages).not.toContain('width: 376px');
  });
});

describe('分期 es/zh/en 文案', () => {
  it('默认西班牙语，三种语言键完全对齐', () => {
    expect(DEFAULT_SHOP_LANG).toBe('es_MX');
    expect(keyPaths(installmentEs).toSorted()).toEqual(keyPaths(installmentEn).toSorted());
    expect(keyPaths(installmentEs).toSorted()).toEqual(keyPaths(installmentZh).toSorted());
  });

  it('未开放能力明确说明未提交、未上传、未签署', () => {
    expect(installmentEs.errors.SUPPLEMENT_UNAVAILABLE).toContain('no se ha enviado');
    expect(installmentEn.errors.SUPPLEMENT_UNAVAILABLE).toContain('no document was submitted');
    expect(installmentZh.errors.SIGN_EVIDENCE_REQUIRED).toContain('未签署');
  });
});
