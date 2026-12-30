import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import en from '@/store/i18n/en';
import es from '@/store/i18n/es';
import zh from '@/store/i18n/zh';

const filename = fileURLToPath(new URL('../index.vue', import.meta.url));
const source = readFileSync(filename, 'utf8');

describe('共享 OrderEvidenceGallery 组件', () => {
  it('脚本与模板可编译且使用分级标题、占位与图片查看器', () => {
    const { descriptor, errors } = parse(source, { filename });
    expect(errors).toEqual([]);
    expect(descriptor.scriptSetup?.lang).toBe('ts');
    const id = 'order-evidence-gallery';
    expect(() => compileScript(descriptor, { id })).not.toThrow();
    expect(compileTemplate({ source: descriptor.template?.content || '', filename, id }).errors).toEqual([]);
  });

  it('按分类渲染缩略图、空态、不可用占位和错误重试', () => {
    for (const token of [
      'v-for="category in categories"',
      ':data-category="category.category"',
      'v-for="asset in category.items"',
      ':data-evidence-code="asset.code"',
      'assetDisplayState(asset, failedCodes)',
      "evidenceGallery.empty",
      "evidenceGallery.noCategoryImages",
      "evidenceGallery.error",
      "evidenceGallery.retry",
      'evidence-tile__placeholder',
      'assetUnavailableReason(asset, failedCodes)',
      "emit('retry')"
    ]) {
      expect(source).toContain(token);
    }
  });

  it('可用影像通过会话拉取为内存图片并点击打开 el-image-viewer 放大', () => {
    for (const token of [
      'loading="lazy"',
      'fetchPreview',
      'URL.createObjectURL(result)',
      'URL.revokeObjectURL',
      'onBeforeUnmount',
      ':src="tileSrc(asset)"',
      '@error="markFailed(asset.code)"',
      '@click="openViewer(asset)"',
      "t('storeWorkbench.evidenceGallery.loadingImage')",
      '<el-image-viewer',
      'v-if="viewerOpen"',
      ':url-list="viewerList"',
      ':initial-index="viewerIndex"',
      '@close="viewerOpen = false"',
      "t('storeWorkbench.evidenceGallery.previewHint')"
    ]) {
      expect(source).toContain(token);
    }
  });

  it('中文、西语、英语均包含画廊分类与占位文案', () => {
    for (const messages of [zh, es, en]) {
      expect(messages.evidenceGallery.title).toBeTruthy();
      for (const category of ['IDENTITY_DOCUMENT', 'LIVENESS', 'SIGNATURE', 'VEHICLE', 'UNKNOWN']) {
        expect((messages.evidenceGallery.category as Record<string, string>)[category]).toBeTruthy();
      }
      for (const code of ['INE_FRONT', 'INE_BACK', 'LIVENESS', 'FACE_MATCH', 'SIGNATURE', 'VIN', 'STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT', 'UNKNOWN']) {
        expect((messages.evidenceGallery.asset as Record<string, string>)[code]).toBeTruthy();
      }
      for (const reason of ['MISSING', 'MOCK_PLACEHOLDER', 'UNSUPPORTED', 'PREVIEW_FAILED', 'UNKNOWN']) {
        expect((messages.evidenceGallery.reason as Record<string, string>)[reason]).toBeTruthy();
      }
    }
  });
});
