import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';

const componentPath = fileURLToPath(new URL('../components/MallCollectionOpsPanel.vue', import.meta.url));
const component = readFileSync(componentPath, 'utf8');
const page = readFileSync(new URL('../index.vue', import.meta.url), 'utf8');

describe('支付运营页商城全款收款视图', () => {
  it('作为独立权限标签嵌入信贷支付运营页', () => {
    expect(page).toContain("auth.hasPermiOr(['mall:collection:order:list'])");
    expect(page).toContain('label="商城全款收款" name="mall" lazy');
    expect(page).toContain('<MallCollectionOpsPanel />');
    expect(page).toContain('activeTab.value = \'mall\'');
  });

  it('提供独立筛选、分页、详情退款且不包含任何资金写操作', () => {
    const parsed = parse(component, { filename: componentPath });
    expect(parsed.errors).toEqual([]);
    expect(() => compileScript(parsed.descriptor, { id: 'mall-collection-ops' })).not.toThrow();
    const template = compileTemplate({ source: parsed.descriptor.template!.content, filename: componentPath, id: 'mall-collection-ops' });
    expect(template.errors).toEqual([]);
    for (const token of ['listMallCollectionOrder', 'getMallCollectionOrder', 'filters.provider', 'filters.channel',
      'filters.sourceType', 'filters.status', 'dateRange', 'el-pagination', 'detail.goods', 'detail.refunds',
      'registeredByEmployeeId', 'confirmedByCustomerId', 'channelRefundNo', '商城收款记录加载失败；信贷支付订单功能不受影响']) {
      expect(component).toContain(token);
    }
    for (const forbidden of ['recoverMallCollectionOrder', 'retryMallCollectionOrder', 'createMallCollectionOrder',
      'updateMallCollectionOrder', 'deleteMallCollectionOrder', '强制成功']) {
      expect(component).not.toContain(forbidden);
    }
  });
});
