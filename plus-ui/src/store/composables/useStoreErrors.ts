import { useRoute, useRouter } from 'vue-router';
import { useStoreSession } from '@/store/stores/session';
import { useStoreWorkbench } from '@/store/stores/workbench';

export function useStoreErrors() {
  const router = useRouter();
  const route = useRoute();
  const session = useStoreSession();
  const workbench = useStoreWorkbench();

  async function handleStoreError(error: unknown): Promise<boolean> {
    const status = (error as { status?: number; response?: { status?: number } })?.status ?? (error as { response?: { status?: number } })?.response?.status;
    if (status !== 401 && status !== 403) return false;
    const destination = session.expire(route.fullPath);
    workbench.clearData();
    await router.replace(destination);
    return true;
  }

  return { handleStoreError };
}
