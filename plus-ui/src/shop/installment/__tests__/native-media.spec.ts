import { afterEach, describe, expect, it, vi } from 'vitest';
import { getTrustedNativeBridge, isTrustedNativeOrigin, requestBrowserCameraPermission, startNativeLiveness } from '../native';
import { InstallmentImageError, prepareInstallmentImage, validateInstallmentImage } from '../media';
import { safeIdentityActionUrl } from '../presentation';

function fakeWindow(origin: string, bridge?: object): Window {
  return { location: { origin }, FolypayNative: bridge } as unknown as Window;
}

describe('受保护原生能力与浏览器降级', () => {
  afterEach(() => vi.restoreAllMocks());

  it('仅精确允许的 origin 能取得桥，不受信来源不能调用', async () => {
    const startLiveness = vi.fn().mockResolvedValue({ accepted: true });
    const target = fakeWindow('https://evil.example', { startLiveness });
    expect(isTrustedNativeOrigin('https://shop.example', ['https://shop.example'])).toBe(true);
    expect(isTrustedNativeOrigin('https://shop.example.evil', ['https://shop.example'])).toBe(false);
    expect(getTrustedNativeBridge(target, ['https://shop.example'])).toBeNull();
    await expect(startNativeLiveness('V1', target, ['https://shop.example'])).rejects.toMatchObject({ code: 'UNTRUSTED_ORIGIN' });
    expect(startLiveness).not.toHaveBeenCalled();
  });

  it('可信桥只接收请求号，无桥浏览器返回明确降级', async () => {
    const startLiveness = vi.fn().mockResolvedValue({ accepted: true });
    const target = fakeWindow('https://shop.example', { startLiveness });
    await startNativeLiveness('V1', target, ['https://shop.example']);
    expect(startLiveness).toHaveBeenCalledWith({ verificationRequestId: 'V1' });
    await expect(startNativeLiveness('V2', fakeWindow('https://shop.example'), ['https://shop.example'])).rejects.toMatchObject({ code: 'NATIVE_UNAVAILABLE' });
    expect(await requestBrowserCameraPermission(undefined)).toBe('UNAVAILABLE');
    expect(await requestBrowserCameraPermission({ getUserMedia: vi.fn().mockRejectedValue(new Error('denied')) } as unknown as MediaDevices)).toBe('DENIED');
  });

  it('托管活体只跳转到批准的HTTPS主机', () => {
    const allowed = ['kyc.dyna.example'];
    expect(safeIdentityActionUrl('https://kyc.dyna.example/static/index.html#/colorful?token=t', allowed))
      .toBe('https://kyc.dyna.example/static/index.html#/colorful?token=t');
    expect(safeIdentityActionUrl('http://kyc.dyna.example/static/index.html', allowed)).toBe('');
    expect(safeIdentityActionUrl('https://kyc.dyna.example.evil.test/static/index.html', allowed)).toBe('');
    expect(safeIdentityActionUrl('https://user:pass@kyc.dyna.example/static/index.html', allowed)).toBe('');
    expect(safeIdentityActionUrl('javascript:alert(1)', allowed)).toBe('');
    expect(safeIdentityActionUrl('https://kyc.dyna.example/static/index.html')).toBe('');
  });
});

describe('受控影像校验和预处理', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('拒绝错误格式、空文件和超限文件，不读取正文', () => {
    expect(() => validateInstallmentImage({ name: 'a.pdf', size: 100, type: 'application/pdf' })).toThrowError(expect.objectContaining({ code: 'IMAGE_TYPE' }));
    expect(() => validateInstallmentImage({ name: 'a.jpg', size: 0, type: 'image/jpeg' })).toThrowError(expect.objectContaining({ code: 'IMAGE_EMPTY' }));
    expect(() => validateInstallmentImage({ name: 'a.jpg', size: 11 * 1024 * 1024, type: 'image/jpeg' })).toThrowError(expect.objectContaining({ code: 'IMAGE_TOO_LARGE' }));
  });

  it('重绘为 JPEG、限制尺寸并移除源文件元数据', async () => {
    const drawImage = vi.fn();
    const blob = new Blob(['synthetic'], { type: 'image/jpeg' });
    const canvas = {
      width: 0,
      height: 0,
      getContext: () => ({ drawImage }),
      toBlob: (callback: (value: Blob) => void) => callback(blob)
    };
    const close = vi.fn();
    vi.stubGlobal('createImageBitmap', vi.fn().mockResolvedValue({ width: 3200, height: 1600, close }));
    vi.stubGlobal('document', { createElement: () => canvas });
    const source = new File(['source-with-metadata'], 'INE Front.png', { type: 'image/png' });
    const prepared = await prepareInstallmentImage(source);
    expect(prepared.width).toBe(1600);
    expect(prepared.height).toBe(800);
    expect(prepared.file.type).toBe('image/jpeg');
    expect(prepared.file.name).toBe('INE_Front.jpg');
    expect(drawImage).toHaveBeenCalled();
    expect(close).toHaveBeenCalled();
  });

  it('解码失败不进入上传', async () => {
    vi.stubGlobal('createImageBitmap', vi.fn().mockRejectedValue(new Error('bad image')));
    const source = new File(['bad'], 'bad.jpg', { type: 'image/jpeg' });
    await expect(prepareInstallmentImage(source)).rejects.toEqual(expect.objectContaining({ code: 'IMAGE_DECODE' }) as InstallmentImageError);
  });
});
