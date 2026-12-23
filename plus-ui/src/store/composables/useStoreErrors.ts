import { useRoute, useRouter } from 'vue-router';
import { useStoreSession } from '@/store/stores/session';
import { useStoreWorkbench } from '@/store/stores/workbench';
import { isStoreAccessRevoked, storeErrorStatus } from '@/store/utils/errors';

export function useStoreErrors() {
  const router = useRouter();
  const route = useRoute();
  const session = useStoreSession();
  const workbench = useStoreWorkbench();

  async function handleStoreError(error: unknown): Promise<boolean> {
    if (isStoreAccessRevoked(error)) {
      const revoked = session.expire(route.fullPath, 'revoked');
      workbench.clearData();
      await router.replace(revoked);
      return true;
    }
    const status = storeErrorStatus(error);
    if (status !== 401 && status !== 403) return false;
    const destination = session.expire(route.fullPath);
    workbench.clearData();
    await router.replace(destination);
    return true;
  }

  return { handleStoreError };
}
