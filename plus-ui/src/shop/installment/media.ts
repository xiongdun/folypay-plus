export const INSTALLMENT_IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp'] as const;
export const INSTALLMENT_MAX_SOURCE_BYTES = 10 * 1024 * 1024;
export const INSTALLMENT_MAX_UPLOAD_BYTES = 4 * 1024 * 1024;

export type ImageValidationError = 'IMAGE_TYPE' | 'IMAGE_TOO_LARGE' | 'IMAGE_EMPTY' | 'IMAGE_DECODE' | 'IMAGE_OUTPUT_TOO_LARGE';

export class InstallmentImageError extends Error {
  constructor(public readonly code: ImageValidationError) {
    super(code);
    this.name = 'InstallmentImageError';
  }
}

export interface PreparedImage {
  file: File;
  width: number;
  height: number;
}

export function validateInstallmentImage(file: Pick<File, 'name' | 'size' | 'type'>): void {
  if (!file.size) throw new InstallmentImageError('IMAGE_EMPTY');
  const extension = file.name.toLowerCase().match(/\.(jpe?g|png|webp)$/)?.[0];
  if (!INSTALLMENT_IMAGE_TYPES.includes(file.type as (typeof INSTALLMENT_IMAGE_TYPES)[number]) || !extension) {
    throw new InstallmentImageError('IMAGE_TYPE');
  }
  if (file.size > INSTALLMENT_MAX_SOURCE_BYTES) throw new InstallmentImageError('IMAGE_TOO_LARGE');
}

async function decodeImage(file: File): Promise<{ source: CanvasImageSource; width: number; height: number; close?: () => void }> {
  if (typeof createImageBitmap === 'function') {
    try {
      const bitmap = await createImageBitmap(file);
      return { source: bitmap, width: bitmap.width, height: bitmap.height, close: () => bitmap.close() };
    } catch {
      throw new InstallmentImageError('IMAGE_DECODE');
    }
  }
  if (typeof document === 'undefined') throw new InstallmentImageError('IMAGE_DECODE');
  const url = URL.createObjectURL(file);
  try {
    const image = new Image();
    image.src = url;
    await image.decode();
    return { source: image, width: image.naturalWidth, height: image.naturalHeight };
  } catch {
    throw new InstallmentImageError('IMAGE_DECODE');
  } finally {
    URL.revokeObjectURL(url);
  }
}

/** 重绘会去除 EXIF 等元数据；上传仍是受控 File，不生成或记录 base64。 */
export async function prepareInstallmentImage(file: File, maxDimension = 1600, quality = 0.82): Promise<PreparedImage> {
  validateInstallmentImage(file);
  const decoded = await decodeImage(file);
  try {
    if (!decoded.width || !decoded.height) throw new InstallmentImageError('IMAGE_DECODE');
    const scale = Math.min(1, maxDimension / Math.max(decoded.width, decoded.height));
    const width = Math.max(1, Math.round(decoded.width * scale));
    const height = Math.max(1, Math.round(decoded.height * scale));
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    const context = canvas.getContext('2d');
    if (!context) throw new InstallmentImageError('IMAGE_DECODE');
    context.drawImage(decoded.source, 0, 0, width, height);
    const blob = await new Promise<Blob | null>(resolve => canvas.toBlob(resolve, 'image/jpeg', quality));
    canvas.width = 1;
    canvas.height = 1;
    if (!blob) throw new InstallmentImageError('IMAGE_DECODE');
    if (blob.size > INSTALLMENT_MAX_UPLOAD_BYTES) throw new InstallmentImageError('IMAGE_OUTPUT_TOO_LARGE');
    const safeName = file.name.replace(/\.[^.]+$/, '').replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 80) || 'document';
    return { file: new File([blob], `${safeName}.jpg`, { type: 'image/jpeg' }), width, height };
  } finally {
    decoded.close?.();
  }
}
