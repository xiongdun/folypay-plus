import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import es from '../i18n/es';
import en from '../i18n/en';
import zh from '../i18n/zh';
import { DEFAULT_STORE_LANG } from '../constants';

const root = fileURLToPath(new URL('..', import.meta.url));
function collect(directory: string, extension: string): string[] {
  return readdirSync(directory).flatMap(name => {
    const path = join(directory, name);
    if (name === '__tests__' || name === 'modules') return [];
    return statSync(path).isDirectory() ? collect(path, extension) : path.endsWith(extension) ? [path] : [];
  });
}
const vueFiles = collect(root, '.vue');
const tsFiles = collect(root, '.ts');
const read = (path: string) => readFileSync(path, 'utf8');
function keyPaths(value: object, prefix = ''): string[] {
  return Object.entries(value).flatMap(([key, nested]) => {
    const path = prefix ? `${prefix}.${key}` : key;
    return nested && typeof nested === 'object' ? keyPaths(nested as object, path) : [path];
  });
}

describe('门店组件编译、隔离和响应式', () => {
  it.each(vueFiles)('%s script setup 与模板可编译', filename => {
    const source = read(filename);
    const { descriptor, errors } = parse(source, { filename });
    expect(errors).toEqual([]);
    expect(descriptor.scriptSetup?.lang).toBe('ts');
    const id = `store-${filename.replace(/[^a-zA-Z0-9]/g, '-')}`;
    expect(() => compileScript(descriptor, { id })).not.toThrow();
    if (descriptor.template) expect(compileTemplate({ source: descriptor.template.content, filename, id }).errors).toEqual([]);
  });

  it('不请求后台菜单或复用后台/客户会话，不输出敏感日志', () => {
    const source = [...vueFiles, ...tsFiles].map(read).join('\n');
    for (const forbidden of ['getInfo(', 'getRouters', '@/shop/store/shop', '@/store/modules/user', '@/utils/auth', 'console.']) expect(source).not.toContain(forbidden);
    const request = read(join(root, 'utils/request.ts'));
    expect(request).toContain('isToken: false');
    expect(request).toContain('getStoreToken');
    expect(source).toContain('X-Store-Upload-Session');
  });

  it('所有路由页面懒加载，公开上传不属于工作台布局', () => {
    const router = read(join(root, 'router.ts'));
    expect(router).not.toContain("import Store");
    expect(router).toContain("component: () => import('@/store/views/upload.vue')");
    expect(router.indexOf("name: 'StorePublicUpload'")).toBeLessThan(router.indexOf("component: () => import('@/store/layout/StoreLayout.vue')"));
    const upload = read(join(root, 'views/upload.vue'));
    for (const token of ['pageshow', 'visibilitychange', 'event.persisted', 'store.restore()', 'store.sourceTicket']) expect(upload).toContain(token);
  });

  it('默认西班牙语，44px，鼠标 hover，375px/桌面网格无固定溢出宽度', () => {
    expect(DEFAULT_STORE_LANG).toBe('es_MX');
    const theme = read(join(root, 'styles/theme.scss'));
    expect(theme).toContain('--store-touch-min-height: 44px');
    expect(theme).toContain('@media (hover: hover) and (pointer: fine)');
    expect(theme).toContain('@media (max-width: 480px)');
    expect(theme).toContain('overflow-x: clip');
    expect(theme).toContain('minmax(0, 1fr)');
    const pages = vueFiles.map(read).join('\n');
    expect(pages).toContain('min(1180px, 100%)');
    expect(pages).not.toContain('width: 376px');
  });

  it('双确认取消无提交，已交付不能普通取消，公开上传无门店数据 API', () => {
    const delivery = read(join(root, 'components/DeliveryPanel.vue'));
    expect(delivery).toContain('storeWorkbench.delivery.first');
    expect(delivery).toContain('storeWorkbench.delivery.second');
    expect(delivery).toContain('cancelDeliveryConfirmation');
    expect(delivery).toContain('cannotCancel');
    const upload = read(join(root, 'views/upload.vue')) + read(join(root, 'stores/upload.ts'));
    for (const forbidden of ['getStoreOrder(', 'getStoreOrders(', 'getStoreOverview(', 'getStoreTimeline(', 'getStoreToken(']) expect(upload).not.toContain(forbidden);
  });
});

describe('门店三语', () => {
  it('es/zh/en 键完全对齐', () => {
    expect(keyPaths(es).toSorted()).toEqual(keyPaths(en).toSorted());
    expect(keyPaths(es).toSorted()).toEqual(keyPaths(zh).toSorted());
  });
});
