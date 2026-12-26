import { beforeEach, describe, expect, it, vi } from 'vitest';

const requestMock = vi.hoisted(() => vi.fn().mockResolvedValue({ code: 200, data: {} }));
vi.mock('@/utils/request', () => ({ default: requestMock }));

import * as productApi from '@/api/credit/product';
import * as customerApi from '@/api/credit/customer';
import * as intakeApi from '@/api/credit/intake';
import * as lineApi from '@/api/credit/line';
import * as grantApi from '@/api/credit/grant';
import * as loanApi from '@/api/credit/loan';
import * as repayApi from '@/api/credit/repayment';
import * as collectionApi from '@/api/credit/collection';
import * as auditApi from '@/api/credit/audit';
import * as productRiskApi from '@/api/credit/product-risk';
import * as verificationApi from '@/api/credit/verification';

const lastRequest = () => requestMock.mock.calls[requestMock.mock.calls.length - 1][0];
const command = { requestId: 'REQ-1', expectedVersion: 'v1', reason: 'test' };

beforeEach(() => requestMock.mockClear());

describe('credit 管理 API 契约', () => {
  it('产品管理路径使用 /credit/admin 前缀且生命周期均为专用 POST', async () => {
    await productApi.listCreditProduct({ productCode: 'CASH', pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/product/list', method: 'get' });
    await productApi.getCreditProduct(1);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/product/1', method: 'get' });
    for (const action of ['onShelfCreditProduct', 'offShelfCreditProduct', 'archiveCreditProduct'] as const) {
      await productApi[action](1, command);
      expect(lastRequest().url).toMatch(new RegExp(`^/credit/admin/product/1/(on-shelf|off-shelf|archive)$`));
      expect(lastRequest().method).toBe('post');
      expect(lastRequest().data).toEqual(command);
    }
  });

  it('客户详情与独立敏感详情接口分离，不提供通用更新路径', async () => {
    await customerApi.listCreditCustomer({ customerNo: 'C001', pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/customer/list', method: 'get' });
    await customerApi.getCreditCustomer(9);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/customer/9', method: 'get' });
    await customerApi.getCreditCustomerSensitive(9);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/customer/9/sensitive', method: 'get' });
  });

  it('进件摘要、原始报文与按原请求恢复路径正确', async () => {
    await intakeApi.listCreditIntake({ applyNo: 'CA1', pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/intake/list', method: 'get' });
    await intakeApi.getCreditIntake(11);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/intake/11', method: 'get' });
    await intakeApi.getCreditIntakeRaw(11);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/intake/11/raw', method: 'get' });
    await intakeApi.recoverCreditIntake(11, command);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/intake/11/recover', method: 'post', data: command });
  });

  it('额度查询与调整/冻结/解冻/复核接口携带 requestId 与版本', async () => {
    await lineApi.listCreditLine({ customerId: 2, pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/line/list', method: 'get' });
    await lineApi.getCreditLine(3);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/line/3', method: 'get' });
    await lineApi.listCreditLineLogs(3);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/line/3/logs', method: 'get' });
    const adjust = { ...command, targetTotal: 5000 };
    await lineApi.requestCreditLineAdjust(3, adjust);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/line/3/adjust', method: 'post', data: adjust });
    await lineApi.decideCreditLineAdjust(7, { requestId: 'R2', approved: true });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/line/reviews/7/decide', method: 'post' });
    await lineApi.freezeCreditLine(3, command);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/line/3/freeze', method: 'post' });
    await lineApi.unfreezeCreditLine(3, command);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/line/3/unfreeze', method: 'post' });
  });

  it('授信详情/审批/拒绝/人工推翻复核路径正确', async () => {
    await grantApi.listCreditGrant({ applyNo: 'CA1', pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/grant/list', method: 'get' });
    await grantApi.getCreditGrant(20);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/grant/20', method: 'get' });
    const grantCommand = { ...command, opinion: '同意' };
    await grantApi.approveCreditGrant(20, grantCommand);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/grant/20/approve', method: 'post', data: grantCommand });
    await grantApi.rejectCreditGrant(20, { ...command, opinion: '材料不足', requestId: 'REQ-2' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/grant/20/reject', method: 'post' });
    const override = { ...command, requestId: 'REQ-3', approveAmount: 1000, adjustReason: '复审' };
    await grantApi.requestCreditGrantOverride(20, override);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/grant/20/override/request', method: 'post', data: override });
    await grantApi.decideCreditGrantOverride(31, { requestId: 'REQ-4', approved: false, note: '不同意' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/grant/reviews/31/decide', method: 'post' });
  });

  it('用信/借据与放款命令没有直接标记成功接口', async () => {
    await loanApi.listCreditLoan({ applyNo: 'LA1', pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/loan/list', method: 'get' });
    await loanApi.getCreditLoan(22);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/loan/22', method: 'get' });
    await loanApi.approveCreditLoan(22, { ...command, opinion: '同意' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/loan/22/approve', method: 'post' });
    await loanApi.disburseCreditLoan(22, command);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/loan/22/disburse', method: 'post', data: command });
    const source = Object.entries(loanApi).map(([name]) => name).join(',');
    expect(source).not.toMatch(/force|success|setStatus/i);
  });

  it('还款计划/申请/待核销/流水/核销恢复接口全覆盖', async () => {
    await repayApi.listCreditRepaySchedule({ loanContractId: 3, pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/repayment/schedule/list', method: 'get' });
    await repayApi.listCreditOverdueSchedule({ pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/repayment/overdue/list', method: 'get' });
    await repayApi.listCreditRepayApply({ applyNo: 'RA1', pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/repayment/apply/list', method: 'get' });
    await repayApi.listCreditPendingPosting({ pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/repayment/pending-posting', method: 'get' });
    await repayApi.getCreditRepay(55);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/repayment/apply/55', method: 'get' });
    await repayApi.listCreditRepayRecord({ loanContractId: 3, pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/repayment/record/list', method: 'get' });
    await repayApi.verifyCreditRepay(55, command);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/repayment/apply/55/verify', method: 'post', data: command });
    await repayApi.deductCreditRepay(55, command);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/repayment/apply/55/deduct', method: 'post', data: command });
  });

  it('催收队列/领取/分派/人工跟进/附件路径正确', async () => {
    await collectionApi.listCreditCollectionQueue({ caseStatus: 'UNASSIGNED', pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/queue', method: 'get' });
    await collectionApi.listCreditCollection({ pageNum: 1, pageSize: 10 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/list', method: 'get' });
    await collectionApi.getCreditCollection(3);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/3', method: 'get' });
    await collectionApi.claimCreditCollection(3, { requestId: 'REQ-CLAIM' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/3/claim', method: 'post' });
    await collectionApi.assignCreditCollection(3, { requestId: 'REQ-ASSIGN', ownerId: 'bob' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/3/assign', method: 'post' });
    await collectionApi.followupCreditCollection(3, {
      requestId: 'REQ-F', collectionType: 'WHATSAPP', collectionResult: '已人工联系', content: '线下WhatsApp跟进'
    });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/3/followup', method: 'post' });
    await collectionApi.getCreditCollectionAttachment(3, 99);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/3/attachments/99', method: 'get' });
  });

  it('审计时间线、风险证据授权摘要与原请求回执路径正确', async () => {
    await auditApi.getCreditAuditTimeline('CREDIT', 20);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/audit/timeline/CREDIT/20', method: 'get' });
    await auditApi.getCreditAuditTimeline('LOAN', 30);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/audit/timeline/LOAN/30', method: 'get' });
    await auditApi.getCreditRiskEvidence('CREDIT', 20);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/audit/risk-evidence/CREDIT/20', method: 'get' });
    await auditApi.getCreditRiskAction('ACT-1');
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/audit/risk-action/ACT-1', method: 'get' });
  });

  it('整个管理 API 不导出强制成功、通用状态修改或账务金额修改函数', async () => {
    const modules = [productApi, customerApi, intakeApi, lineApi, grantApi, loanApi, repayApi, collectionApi, auditApi];
    const names = modules.flatMap(module => Object.keys(module)).join(',');
    expect(names).not.toMatch(/force|markSuccess|setStatus|updateStatus|modifyAmount|writeOffManually/i);
  });
});


describe('credit 风控增强 API 契约', () => {
  it('产品风险配置版本 CRUD 与审批回滚路径', async () => {
    await productRiskApi.listCreditProductRiskConfig({ productId: 1 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/product/risk-config/list', method: 'get' });
    await productRiskApi.createCreditProductRiskConfig({ productId: 1 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/product/risk-config', method: 'post' });
    await productRiskApi.submitCreditProductRiskConfig(2);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/product/risk-config/2/submit', method: 'post' });
    await productRiskApi.approveCreditProductRiskConfig(2, { approvalOpinion: 'ok' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/product/risk-config/2/approve', method: 'post' });
    await productRiskApi.rejectCreditProductRiskConfig(2, { approvalOpinion: 'no' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/product/risk-config/2/reject', method: 'post' });
    await productRiskApi.rollbackCreditProductRiskConfig(2, { approvalOpinion: 'rollback' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/product/risk-config/2/rollback', method: 'post' });
  });

  it('加验状态、申请历史、人工复核与取消路径', async () => {
    await verificationApi.listCreditStepUps({ customerId: 1 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/verification/list', method: 'get' });
    await verificationApi.getCreditApplyVerifications(3);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/verification/apply/3', method: 'get' });
    await verificationApi.reviewCreditStepUp(4, { approved: true, reviewer: 'r', reason: 'ok' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/verification/4/review', method: 'post' });
    await verificationApi.cancelCreditStepUp(4, { reason: 'cancel' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/verification/4/cancel', method: 'post' });
  });

  it('催收分案策略、绩效下钻、结构化催记与承诺接口路径', async () => {
    await collectionApi.listCreditCollectionStrategies();
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/strategy/list', method: 'get' });
    await collectionApi.saveCreditCollectionStrategy({ strategyCode: 'S', versionNo: 'V1', conditionJson: '{}' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/strategy', method: 'post' });
    await collectionApi.activateCreditCollectionStrategy(2);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/strategy/2/activate', method: 'post' });
    await collectionApi.listCollectionPerformance({ dimension: 'COLLECTOR' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/ops/performance', method: 'get' });
    await collectionApi.drillDownCollectionPerformance({ dimension: 'COLLECTOR', groupKey: 'u1' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/ops/performance/drilldown', method: 'get' });
    await collectionApi.submitStructuredCollectionRecord({ requestId: 'R1', loanContractId: 1, collectionType: 'CALL', contactIdentity: 'SELF', contactResult: 'CONNECTED' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/ops/structured-record', method: 'post' });
    await collectionApi.listCreditCollectionPromises(5);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/ops/promises', method: 'get' });
    await collectionApi.markCreditCollectionPromiseKept(6, { caseId: 5, loanContractId: 1 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/ops/promises/6/kept', method: 'post' });
    await collectionApi.cancelCreditCollectionPromise(6, { caseId: 5, loanContractId: 1 });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/ops/promises/6/cancel', method: 'post' });
    await collectionApi.listCreditCollectionAssignments(5);
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/ops/case/5/assignments', method: 'get' });
    await collectionApi.reassignCreditCollectionCase(5, 'u2');
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/collection/ops/case/5/reassign', method: 'post' });
    await lineApi.requestCreditLineLimitAdjust({ requestId: 'LMT-1' });
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/line/limit-adjust', method: 'post' });
    await lineApi.getCreditLineLimitAdjust('LMT-1');
    expect(lastRequest()).toMatchObject({ url: '/credit/admin/line/limit-adjust/LMT-1', method: 'get' });
  });
});
