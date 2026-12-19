import type { InstallmentApplicationData, InstallmentDraftSection } from './types';

export type InstallmentFieldErrors = Record<string, string>;

const CURP_PATTERN = /^[A-Z]{4}\d{6}[HM][A-Z]{5}[A-Z0-9]\d$/;
const RFC_PATTERN = /^(?:[A-ZÑ&]{3}\d{6}[A-Z0-9]{3}|[A-ZÑ&]{4}\d{6}[A-Z0-9]{3})$/;
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function normalizeMexicanPhone(value: string): string {
  const raw = value.trim();
  const compact = raw.replace(/[\s()+-]/g, '');
  if (/^\d{10}$/.test(compact)) return `+52${compact}`;
  if (/^52\d{10}$/.test(compact)) return `+${compact}`;
  return raw.replace(/[\s()-]/g, '');
}

export function isValidMexicanPhone(value: string): boolean {
  return /^\+52[1-9]\d{9}$/.test(normalizeMexicanPhone(value.trim()));
}

export function isValidCurp(value: string): boolean {
  return CURP_PATTERN.test(value.trim().toUpperCase());
}

export function isValidRfc(value: string): boolean {
  return RFC_PATTERN.test(value.trim().toUpperCase());
}

export function isValidIne(value: string): boolean {
  return /^[A-Z0-9]{10,20}$/.test(value.trim().toUpperCase());
}

/** 与 mall InstallmentProfileValidator 相同的 3、7、1 循环权重校验。 */
export function isValidClabe(value: string): boolean {
  const clabe = value.replace(/\s/g, '');
  if (!/^\d{18}$/.test(clabe)) return false;
  const weights = [3, 7, 1];
  let sum = 0;
  for (let index = 0; index < 17; index += 1) sum += Number(clabe[index]) * weights[index % 3];
  return (10 - (sum % 10)) % 10 === Number(clabe[17]);
}

function required(errors: InstallmentFieldErrors, field: string, value: unknown) {
  if (value === undefined || value === null || String(value).trim() === '') errors[field] = 'REQUIRED';
}

/** 返回稳定字段路径和错误代码，消息由 i18n 渲染，错误对象不包含用户输入。 */
export function validateInstallmentApplication(form: InstallmentApplicationData): InstallmentFieldErrors {
  const errors: InstallmentFieldErrors = {};
  const customer = form.customerInfo;
  required(errors, 'customerInfo.customerName', customer.customerName);
  required(errors, 'customerInfo.mobile', customer.mobile);
  if (customer.mobile && !isValidMexicanPhone(customer.mobile)) errors['customerInfo.mobile'] = 'PHONE_MX';
  required(errors, 'customerInfo.curp', customer.curp);
  if (customer.curp && !isValidCurp(customer.curp)) errors['customerInfo.curp'] = 'CURP';
  required(errors, 'customerInfo.rfc', customer.rfc);
  if (customer.rfc && !isValidRfc(customer.rfc)) errors['customerInfo.rfc'] = 'RFC';
  if (customer.ine && !isValidIne(customer.ine)) errors['customerInfo.ine'] = 'INE';
  required(errors, 'customerInfo.ine', customer.ine);
  required(errors, 'customerInfo.documentNumber', customer.documentNumber);
  if (customer.email && !EMAIL_PATTERN.test(customer.email.trim())) errors['customerInfo.email'] = 'EMAIL';
  required(errors, 'customerInfo.birthday', customer.birthday);

  const address = form.addresses[0];
  for (const field of ['state', 'municipality', 'colonia', 'street', 'numExterior', 'postalCode'] as const) {
    required(errors, `addresses.0.${field}`, address?.[field]);
  }
  if (address?.postalCode && !/^\d{5}$/.test(address.postalCode)) errors['addresses.0.postalCode'] = 'POSTAL_CODE';

  const contact = form.contacts[0];
  required(errors, 'contacts.0.firstName', contact?.firstName);
  required(errors, 'contacts.0.relationship', contact?.relationship);
  required(errors, 'contacts.0.mobile', contact?.mobile);
  if (contact?.mobile && !isValidMexicanPhone(contact.mobile)) errors['contacts.0.mobile'] = 'PHONE_MX';
  if (contact?.mobile && customer.mobile && normalizeMexicanPhone(contact.mobile) === normalizeMexicanPhone(customer.mobile)) {
    errors['contacts.0.mobile'] = 'CONTACT_SAME_AS_CUSTOMER';
  }
  if (!contact?.informed) errors['contacts.0.informed'] = 'CONTACT_INFORMED';

  const bank = form.banks[0];
  required(errors, 'banks.0.clabe', bank?.clabe);
  if (bank?.clabe && !isValidClabe(bank.clabe)) errors['banks.0.clabe'] = 'CLABE';
  required(errors, 'banks.0.bankCode', bank?.bankCode);

  const employment = form.employments[0];
  required(errors, 'employments.0.employmentType', employment?.employmentType);
  required(errors, 'employments.0.occupation', employment?.occupation);
  const income = form.finances.find(item => item.financeType === 'INCOME');
  if (income?.amount === undefined || !Number.isFinite(income.amount) || Number(income.amount) <= 0) {
    errors['finances.0.amount'] = 'POSITIVE_AMOUNT';
  }

  for (const docType of ['INE_FRONT', 'INE_BACK'] as const) {
    if (!form.documents.some(item => item.docType === docType && /^oss:\/\/credit\/identity\/[A-Za-z0-9/_\-.]+$/.test(item.fileUrl) && !item.fileUrl.includes('..'))) {
      errors[`documents.${docType}`] = 'REQUIRED_FILE';
    }
  }
  if (!form.consents.some(item => item.consentType && item.noticeVersion && item.consentMethod && item.consentTime)) {
    errors['consents.0'] = 'CONSENT_REQUIRED';
  }
  return errors;
}

/** 空草稿不能覆盖服务端已有内容；0 和 false 是有效输入。 */
export function hasDraftContent(value: unknown): boolean {
  if (value === null || value === undefined) return false;
  if (typeof value === 'string') return value.trim().length > 0;
  if (typeof value === 'number') return Number.isFinite(value);
  if (typeof value === 'boolean') return true;
  if (Array.isArray(value)) return value.some(hasDraftContent);
  if (typeof value === 'object') return Object.values(value as Record<string, unknown>).some(hasDraftContent);
  return false;
}

function anyText(values: unknown[]): boolean {
  return values.some(value => typeof value === 'number' && Number.isFinite(value) || typeof value === 'string' && value.trim().length > 0 || value === true);
}

/** 忽略 INE、国籍、地址类型等默认值，避免加载失败后的“全空表单”覆盖已有草稿。 */
export function hasSectionContent(form: InstallmentApplicationData, section: InstallmentDraftSection): boolean {
  if (section === 'PERSONAL') {
    const value = form.customerInfo;
    return anyText([value.customerName, value.documentNumber, value.curp, value.rfc, value.ine, value.mobile, value.email, value.birthday]);
  }
  if (section === 'ADDRESS') {
    return form.addresses.some(item => anyText([item.state, item.municipality, item.colonia, item.street, item.numExterior, item.numInterior, item.postalCode, item.reference]));
  }
  if (section === 'EMPLOYMENT') {
    return form.employments.some(item => anyText([item.employerName, item.occupation, item.industry, item.monthlyIncome]))
      || form.finances.some(item => anyText([item.amount, item.institution, item.balance]));
  }
  if (section === 'CONTACTS') return form.contacts.some(item => anyText([item.firstName, item.mobile, item.relationship, item.informed]));
  if (section === 'BANK') return form.banks.some(item => anyText([item.clabe, item.bankCode, item.bankName]));
  if (section === 'DOCUMENTS') return form.documents.some(item => /^oss:\/\/credit\/identity\/[A-Za-z0-9/_\-.]+$/.test(item.fileUrl) && !item.fileUrl.includes('..'));
  return form.consents.some(item => anyText([item.consentType, item.noticeVersion, item.consentTime]));
}

export function firstErrorField(errors: InstallmentFieldErrors): string | undefined {
  return Object.keys(errors)[0];
}

/** 证件替换后移除旧 OCR 结果；undefined 在页面表示尚未开始，不伪造服务端状态。 */
export function invalidateOcrForDocumentReplacement<T extends { verificationType: string }>(items: T[]): T[] {
  return items.filter(item => item.verificationType !== 'OCR');
}
