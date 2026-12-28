import { describe, expect, it } from 'vitest';
import { applyEvidencePatch, canDeliverEvidence, emptyEvidenceDraft, evidenceMissingItems, isValidVin, restoreEvidenceDraft, toEvidenceSaveCommand } from '@/store/utils/evidence';
import { shouldPollUploadTicket, ticketAvailability, ticketCountdown, ticketShowsQr } from '@/store/utils/ticket';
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
    incomplete.emergencyContactName = '';
    expect(evidenceMissingItems(incomplete)).toEqual(['LEFT']);
    expect(evidenceMissingItems(incomplete, { requireVin: true, requireEmergency: true })).toEqual(['LEFT', 'EMERGENCY_NAME']);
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

  it('同版本保留本地未保存输入，服务端更高版本或显式刷新才覆盖', () => {
    const server = evidence();
    const dirtyLocal = { ...evidence(), vin: '1HGCM82633A004353', emergencyContactName: 'Edited locally' };
    expect(restoreEvidenceDraft(server, dirtyLocal)).toBe(dirtyLocal);
    expect(restoreEvidenceDraft(server, dirtyLocal, { preferServer: true })).toBe(server);
    expect(restoreEvidenceDraft({ ...server, version: 2 }, dirtyLocal)).toEqual({ ...server, version: 2 });
    const emptyNewOrder = { ...emptyEvidenceDraft('ORDER-1'), vin: '1HGCM82633A004352' };
    expect(restoreEvidenceDraft(emptyEvidenceDraft('ORDER-1'), emptyNewOrder)).toBe(emptyNewOrder);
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
  it('支持服务端绝对过期时间戳，跨时区不被本地时间解析误判过期', () => {
    const expiresAtEpochMs = Date.parse('2026-12-28T10:45:00Z');
    const active = {
      status: 'NEW' as const,
      expiresAt: '2026-12-28 04:45:00',
      expiresAtEpochMs,
      ticket: 'raw-ticket',
      usedAt: undefined,
      revokedAt: undefined
    };
    const now = Date.parse('2026-12-28T10:40:00Z');
    expect(ticketAvailability(active, now)).toBe('AVAILABLE');
    expect(ticketShowsQr(active, now)).toBe(true);
    expect(ticketCountdown(active.expiresAt, now, active.expiresAtEpochMs)).toBe(300);
    expect(ticketAvailability(active, Date.parse('2026-12-28T10:46:00Z'))).toBe('EXPIRED');
  });

  it('刷新后没有原始 ticket 时不展示可扫码，USED 后仍继续轮询证据', () => {
    const active = { ...base, status: 'NEW' as const };
    expect(ticketShowsQr({ ...active, ticket: '' }, now)).toBe(false);
    expect(ticketShowsQr({ ...active, ticket: 'raw-ticket' }, now)).toBe(true);
    expect(ticketShowsQr({ ...active, ticket: 'raw-ticket', status: 'USED', usedAt: '2026-12-19T11:59:00Z' }, now)).toBe(false);
    expect(shouldPollUploadTicket(active, now)).toBe(true);
    expect(shouldPollUploadTicket({ ...active, status: 'USED', usedAt: '2026-12-19T11:59:00Z' }, now)).toBe(true);
    expect(shouldPollUploadTicket({ ...active, status: 'REVOKED', revokedAt: '2026-12-19T11:59:00Z' }, now)).toBe(false);
    expect(shouldPollUploadTicket({ ...active, status: 'EXPIRED' }, now)).toBe(false);
  });
});
