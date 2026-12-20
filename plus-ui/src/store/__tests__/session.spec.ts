import { createPinia, setActivePinia } from 'pinia';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { STORE_CURRENT_KEY, STORE_EMPLOYEE_KEY, STORE_LOGIN_CONTEXT_KEY, STORE_TOKEN_KEY } from '@/store/constants';
import { useStoreSession } from '@/store/stores/session';
import { selectStore, storeLogin, storeLogout } from '@/store/api';
import { registerStoreWorkbenchReset } from '@/store/stores/workbenchReset';
import { MemoryStorage } from './testUtils';

vi.mock('@/store/api', () => ({ storeLogin: vi.fn(), selectStore: vi.fn(), storeLogout: vi.fn() }));

const login = vi.mocked(storeLogin);
const select = vi.mocked(selectStore);
const logout = vi.mocked(storeLogout);

function loginResult(storeCount: number, selectionRequired = storeCount > 1) {
  return {
    data: {
      loginContext: 'temporary-context', expiresIn: 300, employeeId: 7, employeeName: 'Employee', selectionRequired,
      stores: Array.from({ length: storeCount }, (_, index) => ({ storeId: index + 10, storeName: `Store ${index + 10}` }))
    }
  } as any;
}
function selectResult(employeeId = 7, storeId = 10) {
  return { data: { accessToken: `store-token-${storeId}`, expireIn: 600, employeeId, storeId, clientType: 'STORE_PC' } } as any;
}

describe('门店双阶段登录与隔离', () => {
  beforeEach(() => {
    const local = new MemoryStorage();
    local.setItem('Admin-Token', 'admin-or-customer-token');
    vi.stubGlobal('localStorage', local);
    vi.stubGlobal('sessionStorage', new MemoryStorage());
    setActivePinia(createPinia());
    vi.clearAllMocks();
  });

  it('单门店只在第二阶段签发完整会话，且不触碰其他 Token', async () => {
    login.mockResolvedValue(loginResult(1, false));
    let tokenAtFirstStage = 'not-cleared';
    select.mockImplementation(async () => {
      tokenAtFirstStage = localStorage.getItem(STORE_TOKEN_KEY) || '';
      return selectResult();
    });
    const session = useStoreSession();
    expect(await session.login('employee', 'secret')).toBe('AUTHENTICATED');
    expect(tokenAtFirstStage).toBe('');
    expect(session.authenticated).toBe(true);
    expect(localStorage.getItem('Admin-Token')).toBe('admin-or-customer-token');
    expect(localStorage.getItem(STORE_TOKEN_KEY)).toBe('store-token-10');
    expect(select).toHaveBeenCalledWith({ loginContext: 'temporary-context', storeId: 10, clientId: expect.any(String) });
  });

  it('多门店第一阶段没有完整 Token，停用及范围外门店不可选择', async () => {
    login.mockResolvedValue({ ...loginResult(2), data: { ...loginResult(2).data, stores: [{ storeId: 10, storeName: 'Enabled' }, { storeId: 11, storeName: 'Disabled', status: 'DISABLED' }] } } as any);
    select.mockResolvedValue(selectResult());
    const session = useStoreSession();
    expect(await session.login('employee', 'secret')).toBe('SELECT_STORE');
    expect(session.authenticated).toBe(false);
    expect(localStorage.getItem(STORE_TOKEN_KEY)).toBeNull();
    expect(session.loginContext?.stores).toHaveLength(1);
    expect(await session.chooseStore(999)).toBe(false);
    expect(select).not.toHaveBeenCalled();
    expect(await session.chooseStore(10)).toBe(true);
  });

  it('退出和切换清理当前门店缓存、保留其他会话，临时上下文过期安全回登录', async () => {
    login.mockResolvedValue(loginResult(2));
    select.mockResolvedValue(selectResult());
    logout.mockResolvedValue({ data: undefined } as any);
    const session = useStoreSession();
    await session.login('employee', 'secret');
    await session.chooseStore(10);
    localStorage.setItem('folypay.store.cache.orders', JSON.stringify([{ orderNo: 'OTHER' }]));
    expect(await session.switchStore()).toBe('SELECT_STORE');
    expect(session.authenticated).toBe(false);
    expect(localStorage.getItem('folypay.store.cache.orders')).toBeNull();
    expect(localStorage.getItem(STORE_CURRENT_KEY)).toBeNull();
    expect(localStorage.getItem(STORE_EMPLOYEE_KEY)).toBeNull();
    expect(localStorage.getItem('Admin-Token')).toBe('admin-or-customer-token');
    select.mockResolvedValue(selectResult(7, 11));
    await session.chooseStore(11);
    expect(session.currentStore?.storeId).toBe(11);
    await session.logout();
    for (const key of [STORE_TOKEN_KEY, STORE_CURRENT_KEY, STORE_EMPLOYEE_KEY, STORE_LOGIN_CONTEXT_KEY]) expect(localStorage.getItem(key)).toBeNull();
    const route = session.expire('/store/orders/ORDER%201?token=secret');
    expect(route.path).toBe('/store/login');
    expect(route.query.redirect).toBe(encodeURIComponent('/store/orders/ORDER 1'));
  });

  it('过期临时上下文不能选择门店', async () => {
    const session = useStoreSession();
    session.loginContext = { loginContext: 'expired', expiresIn: 1, issuedAt: Date.now() - 5000, employee: { employeeId: 1, employeeName: 'E' }, stores: [{ storeId: 1, storeName: 'S' }] };
    expect(await session.chooseStore(1)).toBe(false);
    expect(session.authenticated).toBe(false);
    expect(select).not.toHaveBeenCalled();
  });

  it('清理门店上下文统一通知 workbench 清理，expire 透传 revoked 原因', async () => {
    let resets = 0;
    const unregister = registerStoreWorkbenchReset(() => { resets += 1; });
    try {
      login.mockResolvedValue(loginResult(2));
      select.mockResolvedValue(selectResult());
      const session = useStoreSession();
      await session.login('employee', 'secret');
      const beforeChoose = resets;
      expect(await session.chooseStore(10)).toBe(true);
      expect(resets).toBeGreaterThan(beforeChoose);
      const route = session.expire('/store/orders/ORDER-1', 'revoked');
      expect(route.query.reason).toBe('revoked');
      expect(session.authenticated).toBe(false);
    } finally {
      unregister();
    }
  });
});
