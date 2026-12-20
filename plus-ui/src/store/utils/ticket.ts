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
