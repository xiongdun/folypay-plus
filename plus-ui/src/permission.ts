import { to as tos } from 'await-to-js';
import { ElMessage } from 'element-plus/es';
import * as NProgressModule from 'nprogress';
import 'nprogress/nprogress.css';
import { usePermissionStore } from '@/store/modules/permission';
import { useSettingsStore } from '@/store/modules/settings';
import { useUserStore } from '@/store/modules/user';
import { getToken } from '@/utils/auth';
import { getShopToken } from '@/shop/utils/auth';
import { isHandledRequestError, isRelogin } from '@/utils/request';
import { isHttp, isPathMatch } from '@/utils/validate';
import router from './router';
import { isShopPath, SHOP_LOGIN_PATH } from '@/shop/router';
import { applyShopLanguage, restoreAdminLanguage } from '@/shop/locale';
import { isStorePath } from '@/store/router';
import { STORE_BASE_PATH, STORE_LOGIN_PATH, STORE_SELECT_PATH, STORE_UPLOAD_PATH } from '@/store/constants';
import { applyStoreLanguage } from '@/store/locale';
import { useStoreSession } from '@/store/stores/session';

const NProgress = ('default' in NProgressModule ? NProgressModule.default : NProgressModule) as typeof NProgressModule;

NProgress.configure({ showSpinner: false });
const whiteList = ['/login', '/register', '/social-callback', '/register*', '/register/*'];

const isWhiteList = (path: string) => {
  return whiteList.some(pattern => isPathMatch(pattern, path));
};

router.beforeEach(async (to, from) => {
  NProgress.start();
  if (isStorePath(to.path)) {
    // 门店与公开上传均不进入后台用户、菜单或客户商城会话流程。
    applyStoreLanguage();
    if (to.path === STORE_UPLOAD_PATH) return true;
    const session = useStoreSession();
    session.syncFromStorage();
    if (to.meta.requiresStoreAuth === true && !session.authenticated) {
      NProgress.done();
      return session.expire(to.fullPath);
    }
    if (to.path === STORE_SELECT_PATH) {
      if (session.authenticated) {
        // 已认证时访问选店页等价于切换门店：先注销旧门店会话并清理内存数据，再进入选店。
        let destination: 'SELECT_STORE' | 'LOGIN' = 'LOGIN';
        try { destination = await session.switchStore(); } catch { destination = 'LOGIN'; }
        NProgress.done();
        if (destination === 'SELECT_STORE') return { path: STORE_SELECT_PATH, query: to.query, replace: true };
        return { path: STORE_LOGIN_PATH, query: { reason: 'expired' } };
      }
      if (!session.loginContext || session.contextExpired(session.loginContext)) {
        session.clear();
        NProgress.done();
        return { path: STORE_LOGIN_PATH, query: { reason: 'expired' } };
      }
    }
    if (to.path === STORE_LOGIN_PATH && session.authenticated) return STORE_BASE_PATH;
    return true;
  }
  if (isShopPath(to.path)) {
    // 商城页面:使用商城语言与独立的登录规则,不加载后台用户信息与后台菜单
    applyShopLanguage();
    if (to.meta.requiresAuth === true && !getShopToken()) {
      NProgress.done();
      return { path: SHOP_LOGIN_PATH, query: { redirect: encodeURIComponent(to.fullPath) } };
    }
    return true;
  }
  restoreAdminLanguage();
  if (getToken()) {
    to.meta.title && useSettingsStore().setTitle(to.meta.title as string);
    /* has token*/
    if (to.path === '/login') {
      NProgress.done();
      return { path: '/' };
    } else if (isWhiteList(to.path)) {
      return true;
    } else {
      if (useUserStore().roles.length === 0) {
        isRelogin.show = true;
        // 判断当前用户是否已拉取完user_info信息
        const [err] = await tos(useUserStore().getInfo());
        if (err) {
          await useUserStore().logout();
          if (!isHandledRequestError(err)) {
            ElMessage.error(err instanceof Error ? err.message : String(err));
          }
          return { path: '/' };
        } else {
          isRelogin.show = false;
          const accessRoutes = await usePermissionStore().generateRoutes();
          // 根据roles权限生成可访问的路由表
          accessRoutes.forEach(route => {
            if (!isHttp(route.path)) {
              router.addRoute(route); // 动态添加可访问路由表
            }
          });
          // hack方法 确保addRoutes已完成
          return {
            path: to.path,
            replace: true,
            params: to.params,
            query: to.query,
            hash: to.hash,
            name: to.name as string
          };
        }
      } else {
        return true;
      }
    }
  } else {
    // 没有token
    if (isWhiteList(to.path)) {
      // 在免登录白名单，直接进入
      return true;
    } else {
      const redirect = encodeURIComponent(to.fullPath || '/');
      NProgress.done();
      return `/login?redirect=${redirect}`; // 否则全部重定向到登录页
    }
  }
});

router.afterEach(() => {
  NProgress.done();
});
