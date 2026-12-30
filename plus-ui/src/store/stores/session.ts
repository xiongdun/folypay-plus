import { defineStore } from 'pinia';
import { computed, ref } from 'vue';
import { selectStore, storeLogin, storeLogout } from '@/store/api';
import type { StoreEmployee, StoreLoginContext, StoreOption } from '@/store/api/types';
import { STORE_BASE_PATH, STORE_CLIENT_ID, STORE_LOGIN_PATH, STORE_SELECT_PATH } from '@/store/constants';
import {
  clearStoreSession,
  getCurrentStore,
  getLoginContext,
  getStoreEmployee,
  getStoreToken,
  saveLastStoreId,
  saveLoginContext,
  saveStoreSession
} from '@/store/utils/storage';
import { safeStoreRedirect } from '@/store/utils/routing';
import { resetStoreWorkbenchState } from '@/store/stores/workbenchReset';

export const useStoreSession = defineStore('store-workbench-session', () => {
  const token = ref(getStoreToken());
  const employee = ref<StoreEmployee | null>(getStoreEmployee());
  const currentStore = ref<StoreOption | null>(getCurrentStore());
  const loginContext = ref<StoreLoginContext | null>(getLoginContext());
  const busy = ref(false);
  const authenticated = computed(() => Boolean(token.value && employee.value && currentStore.value));

  function syncFromStorage(): void {
    token.value = getStoreToken();
    employee.value = getStoreEmployee();
    currentStore.value = getCurrentStore();
    loginContext.value = getLoginContext();
  }

  function clear(): void {
    clearStoreSession();
    token.value = '';
    employee.value = null;
    currentStore.value = null;
    loginContext.value = null;
    resetStoreWorkbenchState();
  }

  function contextExpired(context: StoreLoginContext): boolean {
    return !context.loginContext || context.issuedAt + context.expiresIn * 1000 <= Date.now();
  }

  async function chooseStore(storeId: string | number): Promise<boolean> {
    const context = loginContext.value;
    if (!context || contextExpired(context)) {
      clear();
      return false;
    }
    const store = context.stores.find(item => String(item.storeId) === String(storeId) && item.status !== 'DISABLED');
    if (!store) return false;
    busy.value = true;
    try {
      // 已认证状态下直接调用 chooseStore（例如手工访问 /store/select）时同样必须先注销旧门店会话。
      if (token.value) {
        try { await storeLogout(); } catch { /* 旧会话注销失败不阻止本地清理 */ }
        clear();
        loginContext.value = context;
        saveLoginContext(context);
      }
      const response = await selectStore({ loginContext: context.loginContext, storeId: store.storeId, clientId: STORE_CLIENT_ID });
      if (response.data.clientType !== 'STORE_PC' || String(response.data.storeId) !== String(store.storeId)) {
        clear();
        return false;
      }
      const nextEmployee = { employeeId: response.data.employeeId, employeeName: context.employee.employeeName };
      saveStoreSession({ accessToken: response.data.accessToken, employee: nextEmployee, store });
      saveLastStoreId(nextEmployee.employeeId, store.storeId);
      token.value = response.data.accessToken;
      employee.value = nextEmployee;
      currentStore.value = store;
      resetStoreWorkbenchState();
      return true;
    } finally {
      busy.value = false;
    }
  }

  async function login(username: string, password: string): Promise<'AUTHENTICATED' | 'SELECT_STORE'> {
    busy.value = true;
    clear();
    try {
      const response = await storeLogin({ username: username.trim(), password });
      const result = response.data;
      const stores = result.stores.filter(item => item.status !== 'DISABLED');
      if (!result.loginContext || !stores.length) throw new Error('STORE_UNAVAILABLE');
      const context: StoreLoginContext = {
        loginContext: result.loginContext,
        expiresIn: result.expiresIn,
        employee: { employeeId: result.employeeId, employeeName: result.employeeName },
        stores,
        issuedAt: Date.now()
      };
      loginContext.value = context;
      saveLoginContext(context);
      if (!result.selectionRequired && stores.length === 1 && (await chooseStore(stores[0].storeId))) return 'AUTHENTICATED';
      return 'SELECT_STORE';
    } finally {
      busy.value = false;
    }
  }

  async function logout(): Promise<void> {
    try {
      if (token.value) await storeLogout();
    } finally {
      clear();
    }
  }

  async function switchStore(): Promise<'SELECT_STORE' | 'LOGIN'> {
    const context = loginContext.value;
    try {
      if (token.value) await storeLogout();
    } finally {
      clear();
    }
    if (context && !contextExpired(context)) {
      loginContext.value = context;
      saveLoginContext(context);
      return 'SELECT_STORE';
    }
    return 'LOGIN';
  }

  function expire(redirect?: unknown, reason: 'expired' | 'revoked' = 'expired'): { path: string; query: { redirect: string; reason: string } } {
    clear();
    return { path: STORE_LOGIN_PATH, query: { redirect: encodeURIComponent(safeStoreRedirect(redirect)), reason } };
  }

  function destinationForCurrentSession(): string {
    return authenticated.value ? STORE_BASE_PATH : loginContext.value ? STORE_SELECT_PATH : STORE_LOGIN_PATH;
  }

  return {
    token,
    employee,
    currentStore,
    loginContext,
    busy,
    authenticated,
    syncFromStorage,
    login,
    chooseStore,
    logout,
    switchStore,
    clear,
    expire,
    contextExpired,
    destinationForCurrentSession
  };
});
