import { afterEach, describe, expect, it, vi } from 'vitest';
import { createRequestId, generateUuid } from '../crypto';

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('Web Crypto 请求号', () => {
  it('优先使用浏览器原生 randomUUID', () => {
    const randomUUID = vi.fn(() => '123e4567-e89b-42d3-a456-426614174000');
    vi.stubGlobal('crypto', { randomUUID });

    expect(createRequestId('purchase')).toBe('purchase-123e4567-e89b-42d3-a456-426614174000');
    expect(randomUUID).toHaveBeenCalledOnce();
  });

  it('非安全上下文缺少 randomUUID 时生成 RFC 4122 UUID v4', () => {
    const getRandomValues = vi.fn((bytes: Uint8Array) => {
      bytes.set(Uint8Array.from(bytes, (_, index) => index));
      return bytes;
    });
    vi.stubGlobal('crypto', { getRandomValues });

    expect(generateUuid()).toBe('00010203-0405-4607-8809-0a0b0c0d0e0f');
    expect(createRequestId('purchase')).toBe('purchase-00010203-0405-4607-8809-0a0b0c0d0e0f');
    expect(getRandomValues).toHaveBeenCalledTimes(2);
    expect(getRandomValues.mock.calls[0][0]).toHaveLength(16);
  });
});
