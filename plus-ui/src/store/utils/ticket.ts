import type { UploadTicket, UploadTicketStatus } from '@/store/api/types';

export type TicketAvailability = 'AVAILABLE' | 'EXPIRED' | 'REVOKED' | 'USED' | 'MISSING';

export function ticketAvailability(
  ticket: Pick<UploadTicket, 'status' | 'expiresAt' | 'usedAt' | 'revokedAt'> | null | undefined,
  now: number
): TicketAvailability {
  if (!ticket || ticket.status === 'NONE') return 'MISSING';
  const status: UploadTicketStatus = ticket.status;
  if (status === 'REVOKED' || ticket.revokedAt) return 'REVOKED';
  if (status === 'USED' || ticket.usedAt) return 'USED';
  if (status === 'EXPIRED' || !Number.isFinite(Date.parse(ticket.expiresAt)) || Date.parse(ticket.expiresAt) <= now) return 'EXPIRED';
  return 'AVAILABLE';
}

export function ticketCountdown(expiresAt: string, now: number): number {
  const expires = Date.parse(expiresAt);
  return Number.isFinite(expires) ? Math.max(0, Math.ceil((expires - now) / 1000)) : 0;
}

/** 状态接口不回传原始 ticket：刷新后只有状态没有 ticket 时不能显示“二维码可用”。 */
export function ticketShowsQr(ticket: Pick<UploadTicket, 'ticket' | 'status' | 'expiresAt' | 'usedAt' | 'revokedAt'> | null | undefined, now: number): boolean {
  return ticketAvailability(ticket, now) === 'AVAILABLE' && Boolean(ticket?.ticket);
}

/** 已使用的 ticket 仍要轮询，手机后续保存的证据才能自动回显到 PC。 */
export function shouldPollUploadTicket(
  ticket: Pick<UploadTicket, 'status' | 'expiresAt' | 'usedAt' | 'revokedAt'> | null | undefined,
  now: number
): boolean {
  const availability = ticketAvailability(ticket, now);
  return availability === 'AVAILABLE' || availability === 'USED';
}
