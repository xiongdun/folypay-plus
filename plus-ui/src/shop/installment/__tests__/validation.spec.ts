import { describe, expect, it } from 'vitest';
import { createEmptyApplication } from '../model';
import {
  hasDraftContent,
  hasSectionContent,
  invalidateOcrForDocumentReplacement,
  isValidClabe,
  isValidCurp,
  isValidIne,
  isValidMexicanPhone,
  isValidRfc,
  normalizeMexicanPhone,
  validateInstallmentApplication
} from '../validation';
import { validApplication } from './fixtures';
import { readInstallmentError } from '../errors';

describe('分期墨西哥字段校验', () => {
  it('与后端手机号、CURP、RFC、INE 格式一致', () => {
    expect(isValidMexicanPhone('+52 55 1234 5678')).toBe(true);
    expect(normalizeMexicanPhone('55 1234 5678')).toBe('+525512345678');
    expect(isValidMexicanPhone('+520512345678')).toBe(false);
    expect(isValidCurp('GODE561231HDFRRN09')).toBe(true);
    expect(isValidCurp('bad')).toBe(false);
    expect(isValidRfc('GODE561231XX0')).toBe(true);
    expect(isValidIne('ABC1234567')).toBe(true);
    expect(isValidIne('123')).toBe(false);
  });

  it('CLABE 同时检查 18 位和循环权重校验位', () => {
    expect(isValidClabe('002010077777777771')).toBe(true);
    expect(isValidClabe('002010077777777770')).toBe(false);
    expect(isValidClabe('123')).toBe(false);
  });

  it('返回字段路径而不在错误中携带敏感输入', () => {
    const form = validApplication();
    form.customerInfo.mobile = 'secret-mobile';
    form.customerInfo.curp = 'secret-curp';
    form.banks[0].clabe = '123';
    const errors = validateInstallmentApplication(form);
    expect(errors['customerInfo.mobile']).toBe('PHONE_MX');
    expect(errors['customerInfo.curp']).toBe('CURP');
    expect(errors['banks.0.clabe']).toBe('CLABE');
    expect(JSON.stringify(errors)).not.toContain('secret-mobile');
    expect(JSON.stringify(errors)).not.toContain('secret-curp');
  });

  it('完整合成资料通过校验，缺证件或授权会定位到对应区', () => {
    const form = validApplication();
    expect(validateInstallmentApplication(form)).toEqual({});
    form.documents = form.documents.filter(item => item.docType !== 'INE_FRONT');
    form.consents = [];
    expect(validateInstallmentApplication(form)['documents.INE_FRONT']).toBe('REQUIRED_FILE');
    expect(validateInstallmentApplication(form)['consents.0']).toBe('CONSENT_REQUIRED');
  });

  it('空内容识别保留 0/false，分区检查忽略默认值', () => {
    expect(hasDraftContent({ amount: 0, informed: false })).toBe(true);
    expect(hasDraftContent({ values: ['', null] })).toBe(false);
    const empty = createEmptyApplication();
    for (const section of ['PERSONAL', 'ADDRESS', 'EMPLOYMENT', 'CONTACTS', 'BANK', 'DOCUMENTS', 'CONSENTS'] as const) {
      expect(hasSectionContent(empty, section)).toBe(false);
    }
    const valid = validApplication();
    expect(hasSectionContent(valid, 'PERSONAL')).toBe(true);
    for (const key of Object.keys(valid.customerInfo) as (keyof typeof valid.customerInfo)[]) {
      if (typeof valid.customerInfo[key] === 'string') Object.assign(valid.customerInfo, { [key]: '' });
    }
    expect(hasSectionContent(valid, 'PERSONAL')).toBe(false);
  });

  it('后端字段错误路径归一化为可定位控件', () => {
    expect(readInstallmentError({ message: 'banks[0].clabe: invalid' }).fieldErrors).toEqual({ 'banks.0.clabe': 'INVALID' });
    expect(readInstallmentError({ message: 'documents[INE_FRONT].fileUrl: invalid' }).fieldErrors).toEqual({ 'documents.INE_FRONT': 'INVALID' });
  });

  it('替换证件会移除旧 OCR，不影响其他验证项', () => {
    const items = [{ verificationType: 'OCR', status: 'PASS' }, { verificationType: 'LIVENESS', status: 'PASS' }];
    expect(invalidateOcrForDocumentReplacement(items)).toEqual([{ verificationType: 'LIVENESS', status: 'PASS' }]);
  });
});
