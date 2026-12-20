export type StoreWorkbenchReset = () => void;

const resetters = new Set<StoreWorkbenchReset>();

/** workbench 注册内存清理函数；会话 store 清理上下文时统一触发，避免各调用点漏清。 */
export function registerStoreWorkbenchReset(resetter: StoreWorkbenchReset): () => void {
  resetters.add(resetter);
  return () => {
    resetters.delete(resetter);
  };
}

export function resetStoreWorkbenchState(): void {
  [...resetters].forEach(resetter => resetter());
}
