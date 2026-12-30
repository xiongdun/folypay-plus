import { normalizeMexicanPhone } from './validation';
import type {
  AddressInfo,
  BankInfo,
  ConsentInfo,
  ContactInfo,
  CustomerBasicInfo,
  EmploymentInfo,
  FinanceInfo,
  InstallmentApplicationData,
  InstallmentDocument,
  InstallmentDraftSection,
  InstallmentProgressStage,
  InstallmentStep,
  InstallmentSubmitPayload
} from './types';

/** 主流程展示顺序；结果节点汇总最终审批、放款与还款信息。 */
export const INSTALLMENT_STEPS: InstallmentProgressStage[] = ['DRAFT', 'IDENTITY', 'RISK', 'PLAN', 'CONTRACT', 'DOWN_PAYMENT', 'DELIVERY', 'RESULT'];

export function createEmptyApplication(lang = 'es'): InstallmentApplicationData {
  return {
    customerInfo: {
      documentType: 'INE', documentNumber: '', customerName: '', curp: '', rfc: '', ine: '', gender: '', birthday: '', nationality: 'MX', birthState: '',
      maritalStatus: '', educationLevel: '', mobile: '', email: '', lang
    },
    addresses: [{ addressType: 'HOME', state: '', municipality: '', colonia: '', street: '', numExterior: '', numInterior: '', postalCode: '', reference: '', residenceType: '' }],
    employments: [{ employmentType: '', employerName: '', employerRfc: '', occupation: '', industry: '', incomeProofType: '', payFrequency: '', companyAddress: '', companyPhone: '' }],
    banks: [{ clabe: '', bankCode: '', bankName: '', accountType: 'debito', debitCardNo: '' }],
    contacts: [{ contactRole: 'PERSONAL_REFERENCE', firstName: '', paternalSurname: '', maternalSurname: '', relationship: '', mobile: '', alternatePhone: '', informed: false }],
    finances: [{ financeType: 'INCOME', category: 'NOMINA', frequency: 'mensual', institution: '', proofType: '' }],
    documents: [],
    consents: []
  };
}

function parseContent(value: unknown): Record<string, unknown> | null {
  try {
    const parsed = typeof value === 'string' ? JSON.parse(value) : value;
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? (parsed as Record<string, unknown>) : null;
  } catch {
    return null;
  }
}

function draftDocuments(value: unknown): InstallmentDocument[] {
  if (!Array.isArray(value)) return [];
  return value
    .filter(item => item && typeof item === 'object' && typeof item.fileUrl === 'string'
      && /^oss:\/\/credit\/identity\/[A-Za-z0-9/_\-.]+$/.test(item.fileUrl) && !item.fileUrl.includes('..'))
    .map(item => ({
      docType: item.docType,
      fileUrl: item.fileUrl,
      qualityScore: item.qualityScore,
      evidenceSha256: typeof item.evidenceSha256 === 'string' ? item.evidenceSha256 : undefined,
      documentHash: typeof item.documentHash === 'string' ? item.documentHash : undefined
    })) as InstallmentDocument[];
}

function draftList<T extends object>(value: unknown, fallback: T[]): T[] {
  if (!Array.isArray(value)) return fallback;
  const template = fallback[0] || ({} as T);
  const rows = value
    .filter(item => item && typeof item === 'object' && !Array.isArray(item))
    .map(item => ({ ...template, ...(item as T) }));
  return rows.length ? rows : fallback;
}

/** 后端 BigDecimal 按字符串下发，恢复草稿时还原为表单数值类型。 */
function optionalNumber(value: unknown): number | undefined {
  if (typeof value === 'number') return Number.isFinite(value) ? value : undefined;
  if (typeof value === 'string' && value.trim() !== '') {
    const parsed = Number(value);
    return Number.isFinite(parsed) ? parsed : undefined;
  }
  return undefined;
}

function normalizeFinances(rows: FinanceInfo[]): FinanceInfo[] {
  return rows.map(row => ({
    ...row,
    amount: optionalNumber(row.amount),
    balance: optionalNumber(row.balance),
    remainingTerm: optionalNumber(row.remainingTerm)
  }));
}

/** 合并整份服务端草稿与空表单默认值，兼容历史草稿缺失的字段；未知或损坏内容不覆盖空表单。 */
export function restoreInstallmentApplication(value: unknown, lang = 'es'): InstallmentApplicationData {
  const base = createEmptyApplication(lang);
  const data = parseContent(value);
  if (!data) return base;
  const customer = data.customerInfo && typeof data.customerInfo === 'object' && !Array.isArray(data.customerInfo)
    ? data.customerInfo as Partial<CustomerBasicInfo>
    : {};
  const consents = Array.isArray(data.consents)
    ? data.consents.filter(item => item && typeof item === 'object' && !Array.isArray(item)) as ConsentInfo[]
    : [];
  return {
    customerInfo: { ...base.customerInfo, ...customer },
    addresses: draftList(data.addresses, base.addresses),
    employments: draftList(data.employments, base.employments),
    banks: draftList(data.banks, base.banks),
    contacts: draftList(data.contacts, base.contacts),
    finances: normalizeFinances(draftList(data.finances, base.finances)),
    documents: draftDocuments(data.documents),
    consents
  };
}

/** 只恢复当前订单返回的 section；损坏 JSON 不覆盖空表单，也不伪造已恢复。 */
export function applyDraftSection(application: InstallmentApplicationData, section: InstallmentDraftSection, value: unknown): InstallmentApplicationData {
  const data = parseContent(value);
  if (!data) return application;
  const next = structuredClone(application);
  if (section === 'PERSONAL') {
    const customer = data.customerInfo && typeof data.customerInfo === 'object' ? data.customerInfo : data;
    next.customerInfo = { ...next.customerInfo, ...(customer as Partial<CustomerBasicInfo>) };
  } else if (section === 'ADDRESS' && Array.isArray(data.addresses)) {
    next.addresses = data.addresses as AddressInfo[];
  } else if (section === 'EMPLOYMENT') {
    if (Array.isArray(data.employments)) next.employments = data.employments as EmploymentInfo[];
    if (Array.isArray(data.finances)) next.finances = normalizeFinances(data.finances as FinanceInfo[]);
  } else if (section === 'CONTACTS' && Array.isArray(data.contacts)) {
    next.contacts = data.contacts as ContactInfo[];
  } else if (section === 'BANK' && Array.isArray(data.banks)) {
    next.banks = data.banks as BankInfo[];
  } else if (section === 'DOCUMENTS' && Array.isArray(data.documents)) {
    next.documents = draftDocuments(data.documents);
  } else if (section === 'CONSENTS' && Array.isArray(data.consents)) {
    next.consents = data.consents as ConsentInfo[];
  }
  return next;
}

export function draftSectionData(application: InstallmentApplicationData, section: InstallmentDraftSection): unknown {
  if (section === 'PERSONAL') return application.customerInfo;
  if (section === 'ADDRESS') return { addresses: application.addresses };
  if (section === 'EMPLOYMENT') return { employments: application.employments, finances: application.finances };
  if (section === 'CONTACTS') return { contacts: application.contacts };
  if (section === 'BANK') return { banks: application.banks };
  if (section === 'DOCUMENTS') return { documents: application.documents };
  return { consents: application.consents };
}

export function serializeDraftSection(application: InstallmentApplicationData, section: InstallmentDraftSection): string {
  return JSON.stringify(draftSectionData(application, section));
}

/** 服务端覆盖订单、产品、金额与客户归属；前端只提供资料及必需报文对象。 */
export function buildSubmitPayload(application: InstallmentApplicationData, requestId: string): InstallmentSubmitPayload {
  const clone = JSON.parse(JSON.stringify(application)) as InstallmentApplicationData;
  clone.customerInfo.mobile = normalizeMexicanPhone(clone.customerInfo.mobile);
  clone.customerInfo.curp = clone.customerInfo.curp.trim().toUpperCase();
  clone.customerInfo.rfc = clone.customerInfo.rfc.trim().toUpperCase();
  clone.customerInfo.ine = clone.customerInfo.ine.trim().toUpperCase();
  const financeIncome = clone.finances
    .filter(item => item.financeType === 'INCOME' && Number(item.amount) > 0)
    .reduce((total, item) => total + Number(item.amount), 0);
  clone.employments = clone.employments.map(item => ({
    ...item,
    monthlyIncome: Number(item.monthlyIncome) > 0 ? Number(item.monthlyIncome) : financeIncome || item.monthlyIncome
  }));
  clone.contacts = clone.contacts.map(item => ({ ...item, mobile: normalizeMexicanPhone(item.mobile) }));
  clone.banks = clone.banks.map(item => ({ ...item, clabe: item.clabe.replace(/\s/g, '') }));
  return {
    ...clone,
    documents: application.documents.map(item => ({
      docType: item.docType,
      fileUrl: item.fileUrl,
      qualityScore: item.qualityScore,
      evidenceSha256: item.evidenceSha256,
      documentHash: item.documentHash
    })),
    header: { seqNo: requestId, channel: 'MALL_H5' },
    applyInfo: { purpose: '分期购买' }
  };
}
