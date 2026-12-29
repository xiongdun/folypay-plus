export const CHUNK_RELOAD_STORAGE_KEY = 'folypay-ui:chunk-reload';
const CHUNK_ERROR_PATTERN = /Failed to fetch dynamically imported module|Failed to load module script|Importing a module script failed|error loading dynamically imported module|Loading chunk [\w-]+ failed|Unable to preload CSS|ChunkLoadError/i;
const RELOAD_GUARD_MS = 15000;

interface ChunkRecoveryRouter {
  onError(handler: (error: unknown, to: { fullPath?: string; href?: string }) => void): void;
}

interface RecoveryOptions {
  reload?: (target: string) => void;
  now?: () => number;
  storage?: Pick<Storage, 'getItem' | 'setItem'>;
}

export function isChunkLoadError(error: unknown): boolean {
  const message = error instanceof Error ? error.message : String(error || '');
  return CHUNK_ERROR_PATTERN.test(message);
}

export function shouldReloadForChunkError(target: string, options: RecoveryOptions = {}): boolean {
  const now = (options.now || Date.now)();
  const storage = options.storage ?? (typeof sessionStorage !== 'undefined' ? sessionStorage : undefined);
  if (!storage) return true;
  try {
    const raw = storage.getItem(CHUNK_RELOAD_STORAGE_KEY);
    if (raw) {
      const previous = JSON.parse(raw) as { target?: string; at?: number };
      if (previous.target === target && typeof previous.at === 'number' && now - previous.at < RELOAD_GUARD_MS) {
        return false;
      }
    }
    storage.setItem(CHUNK_RELOAD_STORAGE_KEY, JSON.stringify({ target, at: now }));
  } catch {
    return true;
  }
  return true;
}

export function installChunkLoadRecovery(router: ChunkRecoveryRouter, options: RecoveryOptions = {}): void {
  const reload = options.reload || ((target: string) => {
    if (typeof window !== 'undefined') window.location.assign(target);
  });
  if (typeof window !== 'undefined') {
    window.addEventListener('vite:preloadError', event => {
      event.preventDefault();
      const target = `${window.location.pathname}${window.location.search}`;
      if (shouldReloadForChunkError(target, options)) reload(target);
    });
  }
  router.onError((error, to) => {
    if (!isChunkLoadError(error)) return;
    const target = to?.href || to?.fullPath
      || (typeof window !== 'undefined' ? `${window.location.pathname}${window.location.search}` : '/');
    if (shouldReloadForChunkError(target, options)) reload(target);
  });
}
