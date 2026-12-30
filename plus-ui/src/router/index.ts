import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router';
/* Layout */
import Layout from '@/layout/index.vue';
/**
 * Note: 路由配置项
 *
 * hidden: true                     // 当设置 true 的时候该路由不会再侧边栏出现 如401，login等页面，或者如一些编辑页面/edit/1
 * alwaysShow: true                 // 当你一个路由下面的 children 声明的路由大于1个时，自动会变成嵌套的模式--如组件页面
 *                                  // 只有一个时，会将那个子路由当做根路由显示在侧边栏--如引导页面
 *                                  // 若你想不管路由下面的 children 声明的个数都显示你的根路由
 *                                  // 你可以设置 alwaysShow: true，这样它就会忽略之前定义的规则，一直显示根路由
 * redirect: noRedirect             // 当设置 noRedirect 的时候该路由在面包屑导航中不可被点击
 * name:'router-name'               // 设定路由的名字，一定要填写不然使用<keep-alive>时会出现各种问题
 * query: '{"id": 1, "name": "ry"}' // 访问路由的默认传递参数
 * roles: ['admin', 'common']       // 访问路由的角色权限
 * permissions: ['a:a:a', 'b:b:b']  // 访问路由的菜单权限
 * meta : {
    noCache: true                   // 如果设置为true，则不会被 <keep-alive> 缓存(默认 false)
    title: 'title'                  // 设置该路由在侧边栏和面包屑中展示的名字
    icon: 'svg-name'                // 设置该路由的图标，对应路径src/assets/icons/svg
    breadcrumb: false               // 如果设置为false，则不会在breadcrumb面包屑中显示
    activeMenu: '/system/user'      // 当路由设置了该属性，则会高亮相对应的侧边栏。
  }
 */
// 公共路由
import { shopRoutes } from '@/shop/router';
import { storeRoutes } from '@/store/router';

export const constantRoutes: RouteRecordRaw[] = [
    {
        path: '/redirect',
        component: Layout,
        hidden: true,
        children: [
            {
                path: '/redirect/:path(.*)',
                component: () => import('@/views/redirect/index.vue')
            }
        ]
    },
    {
        path: '/social-callback',
        hidden: true,
        component: () => import('@/layout/components/SocialCallback/index.vue')
    },
    {
        path: '/login',
        component: () => import('@/views/login.vue'),
        hidden: true
    },
    {
        path: '/register',
        component: () => import('@/views/register.vue'),
        hidden: true
    },
    {
        path: '/:pathMatch(.*)*',
        component: () => import('@/views/error/404.vue'),
        hidden: true
    },
    {
        path: '/401',
        component: () => import('@/views/error/401.vue'),
        hidden: true
    },
    {
        path: '',
        component: Layout,
        redirect: '/index',
        children: [
            {
                path: '/index',
                component: () => import('@/views/index.vue'),
                name: 'Index',
                meta: { title: '首页', icon: 'dashboard', affix: true }
            }
        ]
    },
    {
        path: '/user',
        component: Layout,
        hidden: true,
        redirect: 'noredirect',
        children: [
            {
                path: 'profile',
                component: () => import('@/views/system/user/profile/index.vue'),
                name: 'Profile',
                meta: { title: '个人中心', icon: 'user' }
            }
        ]
    },
    // 商城与门店均使用各自独立的会话和布局
    ...shopRoutes,
    ...storeRoutes
];

// 动态路由，基于用户权限动态去加载
export const dynamicRoutes: RouteRecordRaw[] = [
    {
        path: '/risk',
        name: 'RiskDetailRoot',
        component: Layout,
        hidden: true,
        permissions: ['risk:decision:query', 'risk:fraud:query', 'risk:operations:query', 'risk:blacklist:query'],
        children: [
            {
                path: 'decision/detail/:decisionId',
                component: () => import('@/views/risk/decision/detail.vue'),
                name: 'RiskDecisionDetail',
                meta: { title: '风险决策详情', icon: 'documentation', noCache: true, activeMenu: '/risk/decision' }
            }
        ]
    },
    {
        path: '/mall/order/detail/:orderId',
        name: 'MallOrderDetailRoot',
        component: Layout,
        hidden: true,
        permissions: ['mall:order:query'],
        children: [
            {
                path: '',
                component: () => import('@/views/mall/order/detail.vue'),
                name: 'MallOrderDetail',
                meta: { title: '订单详情', icon: 'money', noCache: true, activeMenu: '/mall/order' }
            }
        ]
    },
    {
        path: '/credit/payment',
        name: 'CreditPaymentRoot',
        component: Layout,
        hidden: true,
        permissions: ['credit:payment:order:list', 'credit:payment:recon:list'],
        children: [
            {
                path: '',
                component: () => import('@/views/credit/payment/index.vue'),
                name: 'CreditPaymentOperations',
                meta: { title: '支付运营与对账', icon: 'money', noCache: true, activeMenu: '/credit/payment' }
            }
        ]
    },
    {
        path: '/credit/customer/:snapshotId',
        name: 'CreditCustomerDetailRoot',
        component: Layout,
        hidden: true,
        permissions: ['credit:customer:query'],
        children: [
            {
                path: '',
                component: () => import('@/views/credit/customer/detail.vue'),
                name: 'CreditCustomerDetail',
                meta: { title: '客户全景详情', icon: 'peoples', noCache: true, activeMenu: '/credit/customer' }
            }
        ]
    },
    {
        path: '/credit/intake/:applyId',
        name: 'CreditIntakeDetailRoot',
        component: Layout,
        hidden: true,
        permissions: ['credit:intake:query'],
        children: [
            {
                path: '',
                component: () => import('@/views/credit/intake/detail.vue'),
                name: 'CreditIntakeDetail',
                meta: { title: '进件详情', icon: 'documentation', noCache: true, activeMenu: '/credit/intake' }
            }
        ]
    },
    {
        path: '/credit/grant/:applyId',
        name: 'CreditGrantDetailRoot',
        component: Layout,
        hidden: true,
        permissions: ['credit:grant:apply:query'],
        children: [
            {
                path: '',
                component: () => import('@/views/credit/grant/detail.vue'),
                name: 'CreditGrantDetail',
                meta: { title: '授信详情', icon: 'table', noCache: true, activeMenu: '/credit/grant' }
            }
        ]
    },
    {
        path: '/credit/line/:lineId',
        name: 'CreditLineDetailRoot',
        component: Layout,
        hidden: true,
        permissions: ['credit:grant:line:query', 'credit:product-risk:query'],
        children: [
            {
                path: '',
                component: () => import('@/views/credit/line/detail.vue'),
                name: 'CreditLineDetail',
                meta: { title: '额度详情', icon: 'chart', noCache: true, activeMenu: '/credit/line' }
            }
        ]
    },
    {
        path: '/credit/loan/:loanApplyId',
        name: 'CreditLoanDetailRoot',
        component: Layout,
        hidden: true,
        permissions: ['credit:loan:apply:query'],
        children: [
            {
                path: '',
                component: () => import('@/views/credit/loan/detail.vue'),
                name: 'CreditLoanDetail',
                meta: { title: '用信/借据详情', icon: 'form', noCache: true, activeMenu: '/credit/loan' }
            }
        ]
    },
    {
        path: '/credit/repayment/:repayApplyId',
        name: 'CreditRepayDetailRoot',
        component: Layout,
        hidden: true,
        permissions: ['credit:repay:apply:query'],
        children: [
            {
                path: '',
                component: () => import('@/views/credit/repayment/detail.vue'),
                name: 'CreditRepayDetail',
                meta: { title: '还款详情', icon: 'money', noCache: true, activeMenu: '/credit/repayment' }
            }
        ]
    },
    {
        path: '/credit/collection/:loanContractId',
        name: 'CreditCollectionDetailRoot',
        component: Layout,
        hidden: true,
        permissions: ['credit:collection:query', 'credit:collection:reassign', 'credit:collection:promise'],
        children: [
            {
                path: '',
                component: () => import('@/views/credit/collection/detail.vue'),
                name: 'CreditCollectionDetail',
                meta: { title: '催收详情', icon: 'message', noCache: true, activeMenu: '/credit/collection' }
            }
        ]
    }
];

/**
 * 创建路由
 */
const router = createRouter({
    history: createWebHistory(import.meta.env.VITE_APP_CONTEXT_PATH),
    routes: constantRoutes,
    // 刷新时，滚动条位置还原
    scrollBehavior(to, from, savedPosition) {
        if (savedPosition) {
            return savedPosition;
        }
        return { top: 0 };
    }
});

export default router;
