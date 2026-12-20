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
  InstallmentStep,
  InstallmentSubmitPayload
} from './types';

/** 主流程展示顺序；SUPPLEMENT 与终态由服务端投影单独映射。 */
export const INSTALLMENT_STEPS: InstallmentStep[] = ['DRAFT', 'IDENTITY', 'RISK', 'PLAN', 'CONTRACT', 'DOWN_PAYMENT', 'DELIVERY'];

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
    if (Array.isArray(data.finances)) next.finances = data.finances as FinanceInfo[];
  } else if (section === 'CONTACTS' && Array.isArray(data.contacts)) {
    next.contacts = data.contacts as ContactInfo[];
  } else if (section === 'BANK' && Array.isArray(data.banks)) {
    next.banks = data.banks as BankInfo[];
  } else if (section === 'DOCUMENTS' && Array.isArray(data.documents)) {
    next.documents = data.documents
      .filter(item => item && typeof item === 'object' && typeof item.fileUrl === 'string'
        && /^oss:\/\/credit\/identity\/[A-Za-z0-9/_\-.]+$/.test(item.fileUrl) && !item.fileUrl.includes('..'))
      .map(item => ({
        docType: item.docType,
        fileUrl: item.fileUrl,
        qualityScore: item.qualityScore,
        evidenceSha256: typeof item.evidenceSha256 === 'string' ? item.evidenceSha256 : undefined,
        documentHash: typeof item.documentHash === 'string' ? item.documentHash : undefined
      })) as InstallmentDocument[];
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
  clone.contacts = clone.contacts.map(item => ({ ...item, mobile: normalizeMexicanPhone(item.mobile) }));
  clone.banks = clone.banks.map(item => ({ ...item, clabe: item.clabe.replace(/\s/g, '') }));
  return {
    ...clone,
    documents: application.documents.map(item => ({ docType: item.docType, fileUrl: item.fileUrl, qualityScore: item.qualityScore })),
    header: { seqNo: requestId, channel: 'MALL_H5' },
    applyInfo: { purpose: '分期购买' }
  };
}
