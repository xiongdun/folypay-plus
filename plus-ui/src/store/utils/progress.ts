import type { StoreOrder, StoreOrderSummary, StoreProgressStep, StoreTimelineItem, StoreTimelineResponse } from '@/store/api/types';

const STEP_RANK: Record<StoreProgressStep, number> = {
  UNKNOWN: 0,
  CREATED: 10,
  READY: 20,
  DELIVERY: 30,
  DISBURSEMENT: 30,
  REPAYMENT: 40,
  COMPLETED: 50,
  CANCELLED: 100,
  REJECTED: 100
};

export function progressStep(status: string): StoreProgressStep {
  const steps: Record<string, StoreProgressStep> = {
    PENDING_CREDIT: 'CREATED',
    CREDIT_APPROVED: 'READY',
    DISBURSING: 'DISBURSEMENT',
    REPAYING: 'REPAYMENT',
    COMPLETED: 'COMPLETED',
    LOAN_REJECTED: 'REJECTED',
    CREDIT_REJECTED: 'REJECTED',
    CANCELLED: 'CANCELLED'
  };
  return steps[status] || 'UNKNOWN';
}

export function projectStoreOrder(summary: StoreOrderSummary, timeline: StoreTimelineResponse): StoreOrder {
  return {
    ...summary,
    currentStep: progressStep(timeline.currentStatus || summary.status),
    version: timeline.currentRank,
    timeline: timeline.entries.map(entry => ({
      eventId: entry.code,
      step: progressStep(entry.code),
      status: entry.code,
      occurredAt: entry.occurredAt || '',
      version: entry.rank,
      reached: entry.reached,
      description: entry.label
    }))
  };
}

export function mergeServerProgress(current: StoreOrder | null, incoming: StoreOrder): StoreOrder {
  if (!current || current.orderNo !== incoming.orderNo) return incoming;
  incoming = { ...incoming, delivery: incoming.delivery ?? current.delivery };
  if (incoming.version > current.version) return incoming;
  if (incoming.version < current.version) return { ...current, timeline: mergeTimeline(current.timeline, incoming.timeline) };
  const currentRank = STEP_RANK[current.currentStep] ?? 0;
  const incomingRank = STEP_RANK[incoming.currentStep] ?? 0;
  if (incomingRank < currentRank) return { ...current, timeline: mergeTimeline(current.timeline, incoming.timeline) };
  return { ...incoming, timeline: mergeTimeline(current.timeline, incoming.timeline) };
}

export function mergeTimeline(current: StoreTimelineItem[], incoming: StoreTimelineItem[]): StoreTimelineItem[] {
  const events = new Map<string, StoreTimelineItem>();
  [...current, ...incoming].forEach(event => {
    const previous = events.get(event.eventId);
    if (!previous || event.version >= previous.version) events.set(event.eventId, event);
  });
  return [...events.values()].toSorted((left, right) => left.occurredAt.localeCompare(right.occurredAt) || left.version - right.version);
}

export function isDeliveryProcessing(status?: string): boolean {
  return status === 'ACCEPTED' || status === 'CONFIRMED' || status === 'PROCESSING' || status === 'UNKNOWN';
}

export function canShowRepayment(order: StoreOrder): boolean {
  return ['REPAYING', 'COMPLETED'].includes(order.status) && order.delivery?.status === 'SUCCESS';
}
