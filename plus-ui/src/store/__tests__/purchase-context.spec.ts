import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import { normalizeProcessNo, parsePurchaseResume, resolvePurchaseResume } from '@/store/utils/purchase-context';

describe('到店成交流程号与跨会话恢复', () => {
  it('解析缓存时只信任与流程号匹配的核验状态和订单号', () => {
    expect(parsePurchaseResume(null)).toEqual({ processNo: '', verified: false, orderNo: '' });
    expect(parsePurchaseResume('{broken')).toEqual({ processNo: '', verified: false, orderNo: '' });
    expect(parsePurchaseResume(JSON.stringify({ processNo: ' P1 ', verified: true, orderNo: 'MP1' })))
      .toEqual({ processNo: 'P1', verified: true, orderNo: 'MP1' });
    expect(parsePurchaseResume(JSON.stringify({ processNo: '  ', verified: true, orderNo: 'MP1' })))
      .toEqual({ processNo: '', verified: false, orderNo: '' });
    expect(parsePurchaseResume(JSON.stringify({ processNo: 'P1', verified: false, orderNo: 7 })))
      .toEqual({ processNo: 'P1', verified: false, orderNo: '' });
  });

  it('地址流程号优先且必须由服务端恢复状态；无地址参数时才回退本地缓存', () => {
    const saved = { processNo: 'P_OLD', verified: true, orderNo: 'MP-OLD' };
    expect(resolvePurchaseResume(['P2'], saved)).toEqual({
      processNo: 'P_OLD', changed: false, fromQuery: false, verified: true, orderNo: 'MP-OLD'
    });
    expect(resolvePurchaseResume(undefined, saved)).toEqual({
      processNo: 'P_OLD', changed: false, fromQuery: false, verified: true, orderNo: 'MP-OLD'
    });
    expect(resolvePurchaseResume(' P_NEW ', saved)).toEqual({
      processNo: 'P_NEW', changed: true, fromQuery: true, verified: false, orderNo: ''
    });
    expect(resolvePurchaseResume('P_OLD', saved)).toEqual({
      processNo: 'P_OLD', changed: false, fromQuery: true, verified: false, orderNo: ''
    });
    expect(normalizeProcessNo(['P1'])).toBe('');
  });

  it('到店成交页从地址流程号恢复、按服务端状态刷新并在切换时清理旧上下文和请求号', () => {
    const filename = fileURLToPath(new URL('../views/purchase.vue', import.meta.url));
    const source = readFileSync(filename, 'utf8');
    const parsed = parse(source, { filename });
    expect(parsed.errors).toEqual([]);
    expect(() => compileScript(parsed.descriptor, { id: 'store-purchase-context' })).not.toThrow();
    const template = compileTemplate({ source: parsed.descriptor.template!.content, filename, id: 'store-purchase-context' });
    expect(template.errors).toEqual([]);
    expect(source).toContain('resolvePurchaseResume(route.query.processNo, saved)');
    expect(source).toContain('parsePurchaseResume(sessionStorage.getItem(resumeKey))');
    expect(source).toContain('getFlowStatus(current)');
    expect(source).toContain('watch(() => route.query.processNo');
    expect(source).toContain('resetForProcess(normalized, true)');
    expect(source).toContain('resetForProcess(queryNo, true)');
    expect(source).toContain('sessionStorage.removeItem(requestIdKey)');
    expect(source).toContain('syncRouteProcessNo(target)');
    expect(source).toContain('syncRouteProcessNo(currentProcess)');
    expect(source).toContain('sequence !== statusSequence');
    expect(source).toContain('query.processNo = value');
    expect(source).toContain('delete query.processNo');
  });
});
