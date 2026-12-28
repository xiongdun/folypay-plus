/** 门店价格格式化：不带货币符号，按本地化千分位保留最多两位小数。 */
export function formatStorePrice(value?: number | string | null): string {
  if (value === undefined || value === null || value === '') return '-';
  const num = Number(value);
  if (!Number.isFinite(num)) return String(value);
  return num.toLocaleString('es-MX', { maximumFractionDigits: 2 });
}

/** 统一按浏览器本地时区展示服务端绝对时间；缺少时间戳时兼容旧接口原始时间。 */
export function formatStoreTime(occurredAt?: string | null, occurredAtEpochMs?: number | null): string {
  if (typeof occurredAtEpochMs === 'number' && Number.isFinite(occurredAtEpochMs)) {
    const date = new Date(occurredAtEpochMs);
    if (!Number.isNaN(date.getTime())) {
      const pad = (value: number) => String(value).padStart(2, '0');
      return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
    }
  }
  return occurredAt || '';
}
