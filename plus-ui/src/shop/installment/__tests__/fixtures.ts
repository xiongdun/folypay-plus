import { createEmptyApplication } from '../model';
import type { InstallmentApplicationData, InstallmentJourney, InstallmentPayment, InstallmentVerification, VerificationType } from '../types';

export function makeJourney(overrides: Partial<InstallmentJourney> = {}): InstallmentJourney {
  return {
    mallOrderNo: 'ORDER-1',
    creditApplyNo: 'CREDIT-1',
    orderStatus: 'UNPAID',
    processStatus: 'DRAFT',
    bizStatus: 'DRAFT',
    riskStatus: 'PROCESSING',
    kycStatus: 'PENDING',
    creditAvailability: 'AVAILABLE',
    currentStep: 'DRAFT',
    allowedActions: ['SAVE_DRAFT', 'SUBMIT_PROFILE'],
    requiredVerificationTypes: [],
    requiredSupplements: [],
    verifications: [],
    availablePlans: [],
    version: 1,
    queriedAt: '2026-12-19T10:00:00',
    ...overrides
  };
}

export function makeVerification(type: VerificationType = 'OCR', overrides: Partial<InstallmentVerification> = {}): InstallmentVerification {
  return {
    verificationRequestId: `verify-${type}`,
    mallOrderNo: 'ORDER-1',
    creditApplyNo: 'CREDIT-1',
    verificationType: type,
    status: 'PROCESSING',
    ocrFields: [],
    version: 1,
    ...overrides
  };
}

export function makePayment(overrides: Partial<InstallmentPayment> = {}): InstallmentPayment {
  return {
    paymentNo: 'PAY-1',
    paymentType: 'DOWN_PAYMENT',
    mallOrderNo: 'ORDER-1',
    amount: 1000,
    currency: 'MXN',
    feeAmount: 50,
    taxAmount: 8,
    receivedAmount: 1000,
    channel: 'SPEI',
    status: 'WAIT_PAY',
    finalFlag: 'N',
    ...overrides
  };
}

export function validApplication(): InstallmentApplicationData {
  const value = createEmptyApplication();
  Object.assign(value.customerInfo, {
    documentNumber: 'ABC1234567',
    customerName: 'Synthetic Customer',
    curp: 'GODE561231HDFRRN09',
    rfc: 'GODE561231XX0',
    ine: 'ABC1234567',
    birthday: '1985-12-31',
    mobile: '+525512345678',
    email: 'synthetic@example.invalid'
  });
  Object.assign(value.addresses[0], { state: 'CDMX', municipality: 'Benito Juarez', colonia: 'Centro', street: 'Synthetic', numExterior: '1', postalCode: '01000' });
  Object.assign(value.contacts[0], { firstName: 'Reference', relationship: 'Friend', mobile: '+525587654321', informed: true });
  Object.assign(value.banks[0], { clabe: '002010077777777771', bankCode: '002' });
  Object.assign(value.employments[0], { employmentType: 'formal', occupation: 'Engineer' });
  value.finances[0].amount = 12000;
  value.documents = [
    { docType: 'INE_FRONT', fileUrl: 'oss://credit/identity/synthetic/front.jpg' },
    { docType: 'INE_BACK', fileUrl: 'oss://credit/identity/synthetic/back.jpg' }
  ];
  value.consents = [{ consentType: 'PRIVACY_NOTICE', noticeVersion: '1.0', consentMethod: 'EXPRESS', consentTime: '2026-12-19T10:00:00Z' }];
  return value;
}
