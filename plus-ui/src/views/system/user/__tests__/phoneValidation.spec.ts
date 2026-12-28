import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { describe, expect, it } from 'vitest';

const read = (relativePath: string) =>
  readFileSync(fileURLToPath(new URL(`../../../../${relativePath}`, import.meta.url)), 'utf8');

describe('后台用户手机号表单校验', () => {
  const phonePattern = '/^\\s*\\+?[0-9][0-9\\s()\\-]{8,18}[0-9]\\s*$/';

  it('用户管理表单支持墨西哥与国际号码长度和格式', () => {
    const source = read('views/system/user/index.vue');
    expect(source).toContain('maxlength="20"');
    expect(source).toContain(phonePattern);
    expect(source).toContain('支持墨西哥及国际号码');
  });

  it('个人资料表单与后端手机号规则一致', () => {
    const source = read('views/system/user/profile/userInfo.vue');
    expect(source).toContain('maxlength="20"');
    expect(source).toContain(phonePattern);
    expect(source).toContain('支持墨西哥及国际号码');
  });
});
