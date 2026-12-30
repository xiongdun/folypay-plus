import { describe, expect, it } from 'vitest';
import { buildSubmitPayload, createEmptyApplication, restoreInstallmentApplication } from '../installment/model';

describe('versioned purchase credit draft', () => {
  it('restores the saved form while filling defaults missing from older drafts', () => {
    const restored = restoreInstallmentApplication({
      customerInfo: { customerName: 'Sofía Prueba', mobile: '+525512345678' },
      addresses: [{ state: 'CDMX', postalCode: '03100' }],
      employments: [{ occupation: 'Ingeniera' }],
      finances: [{ amount: 18000 }],
      contacts: [{ firstName: 'Juan Prueba', informed: true }],
      banks: [{ clabe: '002000000001234569', bankCode: '002' }],
      documents: [{
        docType: 'INE_FRONT',
        fileUrl: 'oss://credit/identity/customer-1/front.png',
        evidenceSha256: 'sha-evidence',
        documentHash: 'sha-document'
      }],
      consents: [{ consentType: 'IDENTITY_VERIFICATION', noticeVersion: 'v1', consentMethod: 'EXPRESS', consentTime: '2026-12-24T10:00:00Z' }]
    });

    expect(restored.customerInfo.customerName).toBe('Sofía Prueba');
    expect(restored.customerInfo.documentType).toBe('INE');
    expect(restored.addresses[0].addressType).toBe('HOME');
    expect(restored.addresses[0].state).toBe('CDMX');
    expect(restored.contacts[0].contactRole).toBe('PERSONAL_REFERENCE');
    expect(restored.contacts[0].informed).toBe(true);
    expect(restored.finances[0].financeType).toBe('INCOME');
    expect(restored.finances[0].amount).toBe(18000);
    expect(restored.documents[0].evidenceSha256).toBe('sha-evidence');
    expect(restored.documents[0].documentHash).toBe('sha-document');
    expect(restored.consents[0].consentType).toBe('IDENTITY_VERIFICATION');
  });

  it('ignores corrupted drafts and unsafe document references', () => {
    expect(restoreInstallmentApplication('not-json')).toEqual(createEmptyApplication('es'));
    const restored = restoreInstallmentApplication({
      customerInfo: { customerName: 'Sofía Prueba' },
      documents: [
        { docType: 'INE_FRONT', fileUrl: 'https://example.invalid/front.png' },
        { docType: 'INE_BACK', fileUrl: 'oss://credit/identity/../secret' }
      ]
    });
    expect(restored.customerInfo.customerName).toBe('Sofía Prueba');
    expect(restored.documents).toEqual([]);
  });

  it('keeps controlled upload hashes in the versioned draft payload', () => {
    const form = createEmptyApplication('es');
    form.customerInfo.mobile = '55 1234 5678';
    form.contacts[0].mobile = '55 8765 4321';
    form.finances[0].amount = 12000;
    form.documents = [{
      docType: 'INE_FRONT',
      fileUrl: 'oss://credit/identity/customer-1/front.png',
      evidenceSha256: 'sha-evidence',
      documentHash: 'sha-document'
    }];
    const payload = buildSubmitPayload(form, 'SUBMIT-1');
    expect(payload.customerInfo.mobile).toBe('+525512345678');
    expect(payload.contacts[0].mobile).toBe('+525587654321');
    expect(payload.employments[0].monthlyIncome).toBe(12000);
    expect(payload.documents[0]).toMatchObject({
      evidenceSha256: 'sha-evidence',
      documentHash: 'sha-document'
    });
  });
});
