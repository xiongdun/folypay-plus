import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { describe, expect, it, vi } from 'vitest';
import {
  CHUNK_RELOAD_STORAGE_KEY,
  installChunkLoadRecovery,
  isChunkLoadError,
  shouldReloadForChunkError
} from '../chunkRecovery';

function memoryStorage() {
  const values = new Map<string, string>();
  return {
    getItem: (key: string) => values.get(key) ?? null,
    setItem: (key: string, value: string) => { values.set(key, value); }
  };
}

describe('发布后旧 chunk 加载失败恢复', () => {
  it('识别浏览器与打包器动态模块加载错误', () => {
    expect(isChunkLoadError(new TypeError('Failed to fetch dynamically imported module: http://example/assets/goods-old.js'))).toBe(true);
    expect(isChunkLoadError(new Error('Failed to load module script: Expected a JavaScript-or-Wasm module script'))).toBe(true);
    expect(isChunkLoadError(new Error('Importing a module script failed.'))).toBe(true);
    expect(isChunkLoadError(new Error('Loading chunk 12345 failed.'))).toBe(true);
    expect(isChunkLoadError(new Error('Unable to preload CSS for /assets/app.css'))).toBe(true);
    expect(isChunkLoadError(new Error('普通业务异常'))).toBe(false);
  });

  it('同一目标短时间只自动刷新一次，防止部署缺失时循环刷新', () => {
    const storage = memoryStorage();
    expect(shouldReloadForChunkError('/mall/order', { storage, now: () => 1000 })).toBe(true);
    expect(storage.getItem(CHUNK_RELOAD_STORAGE_KEY)).toContain('/mall/order');
    expect(shouldReloadForChunkError('/mall/order', { storage, now: () => 5000 })).toBe(false);
    expect(shouldReloadForChunkError('/mall/goods', { storage, now: () => 6000 })).toBe(true);
    expect(shouldReloadForChunkError('/mall/order', { storage, now: () => 17000 })).toBe(true);
  });

  it('路由异步组件失败时跳转到目标地址刷新，普通错误不触发刷新', () => {
    let onError: ((error: unknown, to: { fullPath?: string; href?: string }) => void) | undefined;
    const reload = vi.fn();
    const storage = memoryStorage();
    const router = { onError: (handler: typeof onError) => { onError = handler; } };
    vi.stubGlobal('window', {
      location: { pathname: '/index', search: '' },
      addEventListener: vi.fn()
    });
    installChunkLoadRecovery(router, { reload, storage, now: () => 1000 });
    onError?.(new Error('ordinary error'), { fullPath: '/mall/order', href: '/mall/order' });
    expect(reload).not.toHaveBeenCalled();
    onError?.(new Error('Failed to fetch dynamically imported module'), { fullPath: '/mall/order', href: '/index/order' });
    expect(reload).toHaveBeenCalledWith('/index/order');
    onError?.(new Error('Failed to fetch dynamically imported module'), { fullPath: '/mall/order', href: '/index/order' });
    expect(reload).toHaveBeenCalledTimes(1);
    vi.unstubAllGlobals();
  });

  it('监听 vite:preloadError 时阻止默认错误并按当前页面地址刷新', () => {
    let preloadHandler: ((event: { preventDefault: () => void }) => void) | undefined;
    const reload = vi.fn();
    const preventDefault = vi.fn();
    const router = { onError: vi.fn() };
    vi.stubGlobal('window', {
      location: { pathname: '/index', search: '?tab=1' },
      addEventListener: (_name: string, handler: typeof preloadHandler) => { preloadHandler = handler; }
    });
    installChunkLoadRecovery(router, { reload, storage: memoryStorage(), now: () => 1000 });
    preloadHandler?.({ preventDefault });
    expect(preventDefault).toHaveBeenCalled();
    expect(reload).toHaveBeenCalledWith('/index?tab=1');
    vi.unstubAllGlobals();
  });

  it('入口安装恢复逻辑，nginx 禁止缓存 index 并让缺失静态资源返回 404', () => {
    const main = readFileSync(fileURLToPath(new URL('../../main.ts', import.meta.url)), 'utf8');
    expect(main).toContain("import { installChunkLoadRecovery } from '@/utils/chunkRecovery'");
    expect(main).toContain('installChunkLoadRecovery(router)');
    for (const config of [
      fileURLToPath(new URL('../../../nginx.conf', import.meta.url)),
      fileURLToPath(new URL('../../../../script/docker/nginx/conf/nginx.conf', import.meta.url))
    ]) {
      const nginx = readFileSync(config, 'utf8');
      expect(nginx).toContain('location = /index.html');
      expect(nginx).toContain('Cache-Control "no-cache, no-store, must-revalidate"');
      expect(nginx).toContain('location /assets/');
      expect(nginx).toContain('try_files $uri =404;');
      expect(nginx).toContain('immutable');
    }
  });
});
