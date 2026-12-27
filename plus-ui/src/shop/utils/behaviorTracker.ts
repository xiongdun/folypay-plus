import type {
  InstallmentBehaviorEvent,
  InstallmentBehaviorReport
} from '@/shop/installment/types';
import { createRequestId } from '@/utils/crypto';

export interface BehaviorTrackerOptions {
  pageCode: string;
  deviceId?: string;
  sessionId?: string;
  maxEvents?: number;
  now?: () => Date;
  newId?: (prefix: string) => string;
}

export interface BehaviorTracker {
  recordFieldChange(fieldCode: string): void;
  recordCopyPaste(): void;
  buildBatch(): InstallmentBehaviorReport;
  takeBatch(): InstallmentBehaviorReport;
  pendingCount(): number;
}

const DEFAULT_MAX_EVENTS = 180;

function pad(value: number, length = 2): string {
  return String(value).padStart(length, '0');
}

/** 输出与后端 LocalDateTime 兼容的本地时间，不带时区偏移。 */
export function formatLocalDateTime(date: Date): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
    + `T${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
    + `.${pad(date.getMilliseconds(), 3)}`;
}

export function sanitizeFieldCode(value: string | null | undefined): string | undefined {
  if (!value) return undefined;
  const normalized = value.trim().replace(/[^A-Za-z0-9_.:-]/g, '_').slice(0, 64);
  return normalized || undefined;
}

/** 仅取表单控件 id/name 作为字段编码，不读取或上报用户输入值。 */
export function fieldCodeFromTarget(target: EventTarget | null): string | undefined {
  const element = target as HTMLElement | null;
  if (!element) return undefined;
  const raw = element.id || element.getAttribute?.('name') || '';
  return sanitizeFieldCode(raw);
}

/**
 * 结构化申请行为追踪器：只记录事件类型、字段编码与聚合次数/停留时长，
 * 不采集字段值、证件号码、手机号等敏感内容。
 */
export function createBehaviorTracker(options: BehaviorTrackerOptions): BehaviorTracker {
  const now = options.now || (() => new Date());
  const newId = options.newId || createRequestId;
  const maxEvents = options.maxEvents && options.maxEvents > 0 ? options.maxEvents : DEFAULT_MAX_EVENTS;
  const pageCode = sanitizeFieldCode(options.pageCode) || 'credit_form';
  const sessionId = options.sessionId || newId('session');
  const sdkVersion = 'h5-1.0';
  const startedAt = now();
  let events: InstallmentBehaviorEvent[] = [];

  function record(eventType: InstallmentBehaviorEvent['eventType'], fieldCode?: string,
                  attributes: Record<string, unknown> = {}) {
    if (events.length >= maxEvents) return;
    const timestamp = formatLocalDateTime(now());
    events.push({
      eventNo: newId('event'),
      eventType,
      pageCode,
      ...(fieldCode ? { fieldCode } : {}),
      eventTime: timestamp,
      clientTime: timestamp,
      attributes
    });
  }

  record('PAGE_ENTER', undefined, { pageCode });

  function buildBatch(): InstallmentBehaviorReport {
    const durationMs = Math.max(0, now().getTime() - startedAt.getTime());
    const batchEvents = events.map((event, index) => index === 0
      ? { ...event, attributes: { ...event.attributes, durationMs } }
      : { ...event, attributes: { ...event.attributes } });
    return {
      batchNo: newId('behavior'),
      sessionId,
      sourcePlatform: 'H5',
      sdkVersion,
      ...(options.deviceId ? { deviceId: options.deviceId } : {}),
      events: batchEvents
    };
  }

  return {
    recordFieldChange(fieldCode: string) {
      const normalized = sanitizeFieldCode(fieldCode);
      if (!normalized) return;
      record('FIELD_CHANGE', normalized, { modifyCount: 1 });
    },
    recordCopyPaste() {
      record('COPY_PASTE', undefined, { copyCount: 1 });
    },
    buildBatch,
    takeBatch() {
      const batch = buildBatch();
      events = [];
      return batch;
    },
    pendingCount() {
      return events.length;
    }
  };
}
