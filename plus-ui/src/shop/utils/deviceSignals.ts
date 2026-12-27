import type { InstallmentDeviceInfo } from '@/shop/installment/types';
import { getCachedLocation } from '@/shop/utils/geo';
import { generateUuid } from '@/utils/crypto';

const DEVICE_ID_STORAGE_KEY = 'shopDeviceId';
const H5_CAPTURE_VERSION = 'h5-1.0';
let fallbackDeviceId = '';

function readDeviceId(): string {
  try {
    const stored = localStorage.getItem(DEVICE_ID_STORAGE_KEY);
    if (stored && stored.trim()) return stored.trim();
    const created = generateUuid();
    localStorage.setItem(DEVICE_ID_STORAGE_KEY, created);
    return created;
  } catch {
    fallbackDeviceId ||= generateUuid();
    return fallbackDeviceId;
  }
}

function detectOs(userAgent: string): Pick<InstallmentDeviceInfo, 'os' | 'osVersion'> {
  const android = userAgent.match(/Android\s*([\d.]+)?/i);
  if (android) {
    return { os: 'Android', ...(android[1] ? { osVersion: android[1] } : {}) };
  }
  const ios = userAgent.match(/(?:iPhone|iPad|iPod).*?OS\s+(\d+(?:[._]\d+)*)/i);
  if (ios) {
    return { os: 'iOS', ...(ios[1] ? { osVersion: ios[1].replace(/_/g, '.') } : {}) };
  }
  if (/Windows/i.test(userAgent)) return { os: 'Windows' };
  if (/Mac OS X|Macintosh/i.test(userAgent)) return { os: 'macOS' };
  if (/Linux/i.test(userAgent)) return { os: 'Linux' };
  return {};
}

function detectNetworkType(): string | undefined {
  if (typeof navigator === 'undefined') return undefined;
  if (navigator.onLine === false) return 'offline';
  const connection = (navigator as Navigator & {
    connection?: { effectiveType?: string; type?: string };
    mozConnection?: { effectiveType?: string; type?: string };
    webkitConnection?: { effectiveType?: string; type?: string };
  }).connection
    || (navigator as any).mozConnection
    || (navigator as any).webkitConnection;
  const raw = connection?.type || connection?.effectiveType;
  return typeof raw === 'string' && raw.trim() ? raw.trim().toLowerCase() : undefined;
}

/**
 * 采集浏览器能真实获得的基础设备信号。
 * root、模拟器、改机、hook、代理、传感器一致性等字段无法在 H5 可靠检测，保持缺省而非伪造 false。
 */
export function collectShopDeviceInfo(): InstallmentDeviceInfo {
  const userAgent = typeof navigator !== 'undefined' ? navigator.userAgent || '' : '';
  const device: InstallmentDeviceInfo = {
    deviceId: readDeviceId(),
    captureSource: 'H5',
    captureVersion: H5_CAPTURE_VERSION,
    ...detectOs(userAgent)
  };
  const networkType = detectNetworkType();
  if (networkType) device.networkType = networkType;
  try {
    const location = getCachedLocation();
    if (location && Number.isFinite(location.latitude) && Number.isFinite(location.longitude)) {
      device.latitude = location.latitude;
      device.longitude = location.longitude;
    }
  } catch {
    // 会话存储不可用或没有缓存位置时保持位置字段缺省，不主动弹定位授权。
  }
  return device;
}
