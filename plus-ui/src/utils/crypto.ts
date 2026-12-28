import { ecb } from '@noble/ciphers/aes.js';

/**
 * 随机生成32位的字符串
 * @returns {string}
 */
const generateRandomString = (): string => {
  const array = new Uint8Array(32);
  crypto.getRandomValues(array);
  return Array.from(array, b => b.toString(16).padStart(2, '0'))
    .join('')
    .slice(0, 32);
};

/** 生成 UUID v4；非安全上下文没有 randomUUID 时使用同样可用的 getRandomValues 兜底。 */
export const generateUuid = (): string => {
  const webCrypto = globalThis.crypto;
  if (typeof webCrypto.randomUUID === 'function') {
    return webCrypto.randomUUID();
  }
  const bytes = webCrypto.getRandomValues(new Uint8Array(16));
  bytes[6] = (bytes[6] & 0x0f) | 0x40;
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  const hex = Array.from(bytes, byte => byte.toString(16).padStart(2, '0')).join('');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
};

/** 生成带业务前缀的幂等请求号。 */
export const createRequestId = (prefix: string): string => `${prefix}-${generateUuid()}`;

const encoder = new TextEncoder();
const decoder = new TextDecoder();

const bytesToBase64 = (bytes: Uint8Array): string => {
  let binary = '';
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary);
};

const base64ToBytes = (str: string): Uint8Array => {
  const binary = atob(str);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
};

/**
 * 随机生成aes 密钥
 * @returns {Uint8Array}
 */
export const generateAesKey = (): Uint8Array => {
  return encoder.encode(generateRandomString());
};

/**
 * 加密base64
 * @returns {string}
 */
export const encryptBase64 = (bytes: Uint8Array): string => {
  return bytesToBase64(bytes);
};

/**
 * 解密base64
 */
export const decryptBase64 = (str: string): Uint8Array => {
  return base64ToBytes(str);
};

/**
 * 使用密钥对数据进行加密 (AES/ECB/PKCS7Padding 与后端保持一致)
 * @param message
 * @param aesKey
 * @returns {string}
 */
export const encryptWithAes = (message: string, aesKey: Uint8Array): string => {
  const encrypted = ecb(aesKey).encrypt(encoder.encode(message));
  return bytesToBase64(encrypted);
};

/**
 * 使用密钥对数据进行解密
 * @param message
 * @param aesKey
 * @returns {string}
 */
export const decryptWithAes = (message: string, aesKey: Uint8Array): string => {
  const decrypted = ecb(aesKey).decrypt(base64ToBytes(message));
  return decoder.decode(decrypted);
};
