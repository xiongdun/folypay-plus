import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { describe, expect, it } from 'vitest';

const source = readFileSync(fileURLToPath(new URL('../postloan-strategy/index.vue', import.meta.url)), 'utf8');

describe('贷后策略后管页面契约', () => {
  it('使用结构化字段并禁止编辑原始制品', () => {
    for (const token of ['mediumThreshold', 'highThreshold', 'criticalThreshold', 'overdueRiskDelta', 'lostContactRisk', 'missingBehaviorScorePath', 'definition.actions', '只读规范制品']) expect(source).toContain(token);
    expect(source).not.toContain('v-model="detail.definitionJson"');
  });

  it('覆盖试算、权限操作和未成熟观察', () => {
    for (const token of ['previewPostloanStrategy', 'risk:postloan:approve', 'risk:postloan:publish', 'risk:postloan:rollback', 'expectedChampionVersionId', 'promotionConclusionAllowed', '行为评分缺失', 'window.prompt']) expect(source).toContain(token);
  });
});
