import type { InstallmentFieldErrors } from './validation';

export function normalizeInstallmentField(field: string): string {
  const normalized = field.replace(/^application\./, '').replace(/\[([A-Za-z0-9_]+)\]/g, '.$1');
  const document = normalized.match(/^documents\.(INE_FRONT|INE_BACK|CURP|ADDRESS_PROOF|INCOME_PROOF|SELFIE|BANK_CARD)\.fileUrl$/);
  return document ? `documents.${document[1]}` : normalized;
}

export interface InstallmentErrorInfo {
  status?: number;
  code?: string;
  message?: string;
  fieldErrors: InstallmentFieldErrors;
}

/** 只提取定位信息，不记录或上报可能包含敏感正文的响应。 */
export function readInstallmentError(error: unknown): InstallmentErrorInfo {
  const source = (error || {}) as {
    status?: number;
    code?: string;
    message?: string;
    response?: { status?: number; data?: { code?: number | string; msg?: string; message?: string; data?: unknown } };
  };
  const responseData = source.response?.data;
  const body = responseData?.data && typeof responseData.data === 'object' ? (responseData.data as Record<string, unknown>) : undefined;
  const rawFields = body?.fieldErrors || body?.fields || body?.errors;
  const fieldErrors: InstallmentFieldErrors = {};
  if (rawFields && typeof rawFields === 'object' && !Array.isArray(rawFields)) {
    for (const [field, message] of Object.entries(rawFields as Record<string, unknown>)) {
      if (/^[a-zA-Z0-9_.[\]-]+$/.test(field)) fieldErrors[normalizeInstallmentField(field)] = typeof message === 'string' ? message : 'INVALID';
    }
  }
  const message = body?.message?.toString() || responseData?.msg || responseData?.message || source.message;
  const fieldMatch = message?.match(/^([a-zA-Z][a-zA-Z0-9_.[\]-]*):/);
  if (fieldMatch && !Object.keys(fieldErrors).length) fieldErrors[normalizeInstallmentField(fieldMatch[1])] = 'INVALID';
  return {
    status: source.status || source.response?.status || (responseData?.code === 401 ? 401 : undefined),
    code: body?.code?.toString() || source.code || responseData?.code?.toString(),
    message,
    fieldErrors
  };
}

export function isDraftConflict(error: unknown): boolean {
  const info = readInstallmentError(error);
  return info.status === 409 || info.code === 'DRAFT_VERSION_CONFLICT' || info.code === 'VERSION_CONFLICT' || !!info.message?.includes('草稿版本冲突');
}

export function isPlanExpired(error: unknown): boolean {
  const info = readInstallmentError(error);
  return info.code === 'PLAN_EXPIRED' || info.code === 'OFFER_EXPIRED';
}
