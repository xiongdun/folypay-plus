import {
  STORE_CACHE_PREFIX,
  STORE_CURRENT_KEY,
  STORE_EMPLOYEE_KEY,
  STORE_LOGIN_CONTEXT_KEY,
  STORE_TOKEN_KEY
} from '@/store/constants';
import type { StoreEmployee, StoreLoginContext, StoreOption } from '@/store/api/types';

export interface StorageLike {
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
  removeItem(key: string): void;
  key(index: number): string | null;
  readonly length: number;
}

function browserStorage(): StorageLike | undefined {
  return typeof localStorage === 'undefined' ? undefined : localStorage;
}

function readJson<T>(storage: StorageLike | undefined, key: string): T | null {
  const value = storage?.getItem(key);
  if (!value) return null;
  try {
    return JSON.parse(value) as T;
  } catch {
    storage?.removeItem(key);
    return null;
  }
}

export function getStoreToken(storage = browserStorage()): string {
  return storage?.getItem(STORE_TOKEN_KEY) || '';
}

export function getStoreEmployee(storage = browserStorage()): StoreEmployee | null {
  return readJson<StoreEmployee>(storage, STORE_EMPLOYEE_KEY);
}

export function getCurrentStore(storage = browserStorage()): StoreOption | null {
  return readJson<StoreOption>(storage, STORE_CURRENT_KEY);
}

export function getLoginContext(storage = browserStorage()): StoreLoginContext | null {
  return readJson<StoreLoginContext>(storage, STORE_LOGIN_CONTEXT_KEY);
}

export function saveLoginContext(context: StoreLoginContext, storage = browserStorage()): void {
  clearStoreSession(storage, false);
  storage?.setItem(STORE_LOGIN_CONTEXT_KEY, JSON.stringify(context));
}

export function saveStoreSession(
  session: { accessToken: string; employee: StoreEmployee; store: StoreOption },
  storage = browserStorage()
): void {
  if (!session.accessToken || session.store.status === 'DISABLED') return;
  clearStoreSession(storage, false);
  storage?.setItem(STORE_TOKEN_KEY, session.accessToken);
  storage?.setItem(STORE_EMPLOYEE_KEY, JSON.stringify(session.employee));
  storage?.setItem(STORE_CURRENT_KEY, JSON.stringify(session.store));
}

function lastStoreKey(employeeId: string | number): string {
  return `${STORE_CACHE_PREFIX}last-store:${employeeId}`;
}

export function getLastStoreId(employeeId: string | number, storage = browserStorage()): string {
  return storage?.getItem(lastStoreKey(employeeId)) || '';
}

export function saveLastStoreId(employeeId: string | number, storeId: string | number, storage = browserStorage()): void {
  storage?.setItem(lastStoreKey(employeeId), String(storeId));
}

export function clearStoreSession(storage = browserStorage(), clearLoginContext = true): void {
  storage?.removeItem(STORE_TOKEN_KEY);
  storage?.removeItem(STORE_EMPLOYEE_KEY);
  storage?.removeItem(STORE_CURRENT_KEY);
  if (clearLoginContext) storage?.removeItem(STORE_LOGIN_CONTEXT_KEY);
  if (!storage) return;
  const cacheKeys: string[] = [];
  // 上次门店选择按员工保留，退出/立即切换时不清除，便于下次登录预选。
  for (let index = 0; index < storage.length; index += 1) {
    const key = storage.key(index);
    if (key?.startsWith(STORE_CACHE_PREFIX) && !key.includes('last-store:')) cacheKeys.push(key);
  }
  cacheKeys.forEach(key => storage.removeItem(key));
}
