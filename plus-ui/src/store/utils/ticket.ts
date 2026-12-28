import type { UploadTicket, UploadTicketStatus } from '@/store/api/types';

export type TicketAvailability = 'AVAILABLE' | 'EXPIRED' | 'REVOKED' | 'USED' | 'MISSING';

/** 优先使用服务端绝对时间戳，避免无时区本地时间在跨时区浏览器中被误判过期。 */
export function expiryEpoch(expiresAt?: string | null, expiresAtEpochMs?: number | string | null): number {
  if (expiresAtEpochMs !== undefined && expiresAtEpochMs !== null && expiresAtEpochMs !== '') {
    const epoch = Number(expiresAtEpochMs);
    if (Number.isFinite(epoch)) return epoch;
  }
  return expiresAt ? Date.parse(expiresAt) : Number.NaN;
}

export function ticketAvailability(
  ticket: Pick<UploadTicket, 'status' | 'expiresAt' | 'expiresAtEpochMs' | 'usedAt' | 'revokedAt'> | null | undefined,
  now: number
): TicketAvailability {
  if (!ticket || ticket.status === 'NONE') return 'MISSING';
  const status: UploadTicketStatus = ticket.status;
  if (status === 'REVOKED' || ticket.revokedAt) return 'REVOKED';
  if (status === 'USED' || ticket.usedAt) return 'USED';
  const expires = expiryEpoch(ticket.expiresAt, ticket.expiresAtEpochMs);
  if (status === 'EXPIRED' || !Number.isFinite(expires) || expires <= now) return 'EXPIRED';
  return 'AVAILABLE';
}

export function ticketCountdown(expiresAt: string, now: number, expiresAtEpochMs?: number): number {
  const expires = expiryEpoch(expiresAt, expiresAtEpochMs);
  return Number.isFinite(expires) ? Math.max(0, Math.ceil((expires - now) / 1000)) : 0;
}

/** 状态接口不回传原始 ticket：刷新后只有状态没有 ticket 时不能显示“二维码可用”。 */
export function ticketShowsQr(ticket: Pick<UploadTicket, 'ticket' | 'status' | 'expiresAt' | 'expiresAtEpochMs' | 'usedAt' | 'revokedAt'> | null | undefined, now: number): boolean {
  return ticketAvailability(ticket, now) === 'AVAILABLE' && Boolean(ticket?.ticket);
}

/** 已使用的 ticket 仍要轮询，手机后续保存的证据才能自动回显到 PC。 */
export function shouldPollUploadTicket(
  ticket: Pick<UploadTicket, 'status' | 'expiresAt' | 'expiresAtEpochMs' | 'usedAt' | 'revokedAt'> | null | undefined,
  now: number
): boolean {
  const availability = ticketAvailability(ticket, now);
  return availability === 'AVAILABLE' || availability === 'USED';
}
