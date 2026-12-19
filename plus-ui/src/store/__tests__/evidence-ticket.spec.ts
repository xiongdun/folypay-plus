import { describe, expect, it } from 'vitest';
import { applyEvidencePatch, canDeliverEvidence, emptyEvidenceDraft, evidenceMissingItems, isValidVin, restoreEvidenceDraft, toEvidenceSaveCommand } from '@/store/utils/evidence';
import { ticketAvailability, ticketCountdown } from '@/store/utils/ticket';
import { evidence } from './testUtils';

describe('证据完整性与草稿恢复', () => {
  it('VIN 严格为 17 位且排除 I/O/Q，钢印和四向图片及授权必传', () => {
    expect(isValidVin('1HGCM82633A004352')).toBe(true);
    expect(isValidVin('1HGCM82633A00435I')).toBe(false);
    expect(isValidVin('short')).toBe(false);
    const complete = evidence();
    expect(evidenceMissingItems(complete)).toEqual([]);
    expect(canDeliverEvidence(complete, '1HGCM82633A004352')).toBe(true);
    expect(canDeliverEvidence(complete, '1HGCM82633A004353')).toBe(false);
    const incomplete = evidence();
    delete incomplete.images.LEFT;
    incomplete.authorizationConfirmed = false;
    expect(evidenceMissingItems(incomplete)).toEqual(['LEFT', 'EMERGENCY_AUTHORIZATION']);
    expect(toEvidenceSaveCommand(complete)).toMatchObject({ orderNo: 'ORDER-1', expectedVersion: 1, authorizationConfirmed: true });
  });

  it('空草稿、低版本和其他订单不能覆盖服务端证据', () => {
    const server = evidence();
    const empty = emptyEvidenceDraft('ORDER-1');
    expect(restoreEvidenceDraft(server, empty)).toBe(server);
    expect(restoreEvidenceDraft({ ...server, version: 0 }, { ...server, vin: '1HGCM82633A004353', version: 2 })?.version).toBe(2);
    expect(restoreEvidenceDraft(server, { ...empty, orderNo: 'OTHER' })).toBe(server);
    expect(applyEvidencePatch(server, { version: 0, vin: '' }, 'ORDER-1')).toBe(server);
    expect(applyEvidencePatch(server, { version: 2, vin: '', images: {}, emergencyContactName: '', emergencyContactPhone: '', authorizationConfirmed: false }, 'ORDER-1')).toBe(server);
    expect(applyEvidencePatch(server, { version: 2, vin: '1HGCM82633A004353' }, 'OTHER')).toBe(server);
  });
});

describe('一次性 ticket 全状态', () => {
  const now = Date.parse('2026-12-19T12:00:00Z');
  const base = { expiresAt: '2026-12-19T12:05:00Z', generation: 1 };
  it.each([
    ['NEW', undefined, undefined, 'AVAILABLE'],
    ['ACTIVE', undefined, undefined, 'AVAILABLE'],
    ['USED', '2026-12-19T11:59:00Z', undefined, 'USED'],
    ['REVOKED', undefined, '2026-12-19T11:59:00Z', 'REVOKED'],
    ['EXPIRED', undefined, undefined, 'EXPIRED']
  ] as const)('%s 映射为 %s', (status, usedAt, revokedAt, expected) => {
    expect(ticketAvailability({ status, usedAt, revokedAt, ...base }, now)).toBe(expected);
  });
  it('到期、非法时间、状态矛盾和缺失均安全拒绝', () => {
    expect(ticketAvailability({ ...base, status: 'NEW', expiresAt: '2026-12-19T12:00:00Z' }, now)).toBe('EXPIRED');
    expect(ticketAvailability({ ...base, status: 'NEW', expiresAt: 'invalid' }, now)).toBe('EXPIRED');
    expect(ticketAvailability({ ...base, status: 'NEW', revokedAt: '2026-12-19T11:59:00Z' }, now)).toBe('REVOKED');
    expect(ticketAvailability(null, now)).toBe('MISSING');
    expect(ticketAvailability({ ...base, status: 'NONE' }, now)).toBe('MISSING');
    expect(ticketCountdown(base.expiresAt, now)).toBe(300);
    expect(ticketCountdown('2026-12-19T11:00:00Z', now)).toBe(0);
  });
});
