import { STORE_BASE_PATH, STORE_LOGIN_PATH } from '@/store/constants';

export function safeStoreRedirect(value: unknown): string {
  if (typeof value !== 'string') return STORE_BASE_PATH;
  let decoded = value;
  try {
    decoded = decodeURIComponent(value);
  } catch {
    return STORE_BASE_PATH;
  }
  const path = decoded.split(/[?#]/, 1)[0];
  if (!path.startsWith(`${STORE_BASE_PATH}/`) || path.startsWith('//') || path === STORE_LOGIN_PATH || path === `${STORE_BASE_PATH}/upload`) {
    return STORE_BASE_PATH;
  }
  return path;
}
