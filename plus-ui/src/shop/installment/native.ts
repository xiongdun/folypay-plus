export type NativeCapabilityErrorCode = 'UNTRUSTED_ORIGIN' | 'NATIVE_UNAVAILABLE' | 'PERMISSION_DENIED' | 'CAPABILITY_FAILED';

export class NativeCapabilityError extends Error {
  constructor(public readonly code: NativeCapabilityErrorCode) {
    super(code);
    this.name = 'NativeCapabilityError';
  }
}

export interface ProtectedNativeBridge {
  startLiveness?(payload: { verificationRequestId: string }): Promise<unknown>;
}

interface NativeWindow extends Window {
  FolypayNative?: ProtectedNativeBridge;
}

/** 环境变量未显式配置时默认禁用受保护原生桥，不能因对象存在就信任它。 */
export function allowedNativeOrigins(configured = import.meta.env.VITE_APP_SHOP_NATIVE_ORIGINS as string | undefined): string[] {
  return (configured || '')
    .split(',')
    .map(value => value.trim())
    .filter(Boolean);
}

export function isTrustedNativeOrigin(origin: string, allowed: string[] = allowedNativeOrigins()): boolean {
  return allowed.includes(origin);
}

export function getTrustedNativeBridge(
  target: Window = window,
  allowed: string[] = allowedNativeOrigins()
): ProtectedNativeBridge | null {
  if (!isTrustedNativeOrigin(target.location.origin, allowed)) return null;
  return (target as NativeWindow).FolypayNative || null;
}

/** 只传非敏感请求号；不受信来源和无桥浏览器均走明确的 H5 降级提示。 */
export async function startNativeLiveness(
  verificationRequestId: string,
  target: Window = window,
  allowed: string[] = allowedNativeOrigins()
): Promise<unknown> {
  if (!isTrustedNativeOrigin(target.location.origin, allowed)) throw new NativeCapabilityError('UNTRUSTED_ORIGIN');
  const bridge = getTrustedNativeBridge(target, allowed);
  if (!bridge?.startLiveness) throw new NativeCapabilityError('NATIVE_UNAVAILABLE');
  try {
    return await bridge.startLiveness({ verificationRequestId });
  } catch {
    throw new NativeCapabilityError('CAPABILITY_FAILED');
  }
}

export async function requestBrowserCameraPermission(mediaDevices?: MediaDevices): Promise<'GRANTED' | 'DENIED' | 'UNAVAILABLE'> {
  if (!mediaDevices?.getUserMedia) return 'UNAVAILABLE';
  try {
    const stream = await mediaDevices.getUserMedia({ video: true, audio: false });
    stream.getTracks().forEach(track => track.stop());
    return 'GRANTED';
  } catch {
    return 'DENIED';
  }
}
