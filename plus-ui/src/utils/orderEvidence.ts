const ABSOLUTE_URL = /^(?:https?:)?\/\//i;
const DATA_URL = /^(?:data|blob):/i;

/**
 * 订单影像预览地址解析：后端未配置网关公网地址时会返回 `/resource/...` 相对路径，
 * 浏览器直接使用会落到前端页面域名（测试环境 9300 返回 index.html 破图），
 * 需拼接到 API 网关代理基址（VITE_APP_BASE_API，如 `/prod-api` 或开发代理 `/dev-api`）。
 */
export function resolveEvidencePreviewUrl(url?: string | null, baseApi: string = import.meta.env.VITE_APP_BASE_API || ''): string {
  const value = (url || '').trim();
  if (!value) return '';
  if (ABSOLUTE_URL.test(value) || DATA_URL.test(value)) return value;
  if (value.startsWith('/resource/')) {
    const base = (baseApi || '').trim().replace(/\/+$/, '');
    return base ? `${base}${value}` : value;
  }
  return value;
}
