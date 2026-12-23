import { createRouter, createWebHistory } from 'vue-router';
import { useAuthStore } from '@/stores/auth';
import MenuView from '@/views/customer/MenuView.vue';
import OrderStatusView from '@/views/customer/OrderStatusView.vue';
import LoginView from '@/views/admin/LoginView.vue';
import AdminLayout from '@/components/admin/AdminLayout.vue';
import KitchenBoardView from '@/views/admin/KitchenBoardView.vue';
import MenuManageView from '@/views/admin/MenuManageView.vue';
import TableManageView from '@/views/admin/TableManageView.vue';
import PermissionManageView from '@/views/admin/PermissionManageView.vue';

declare module 'vue-router' {
  interface RouteMeta {
    title?: string;
    requiresAuth?: boolean;
    requiredPermissions?: string[];
  }
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      redirect: '/menu?table=T01',
    },
    {
      path: '/menu',
      name: 'customer-menu',
      component: MenuView,
      meta: { title: '顧客點餐｜一畝田手工拉麵' },
    },
    {
      path: '/orders/:orderNo',
      name: 'order-status',
      component: OrderStatusView,
      meta: { title: '訂單即時進度｜一畝田手工拉麵' },
    },
    {
      path: '/admin/login',
      name: 'admin-login',
      component: LoginView,
      meta: { title: '後台管理登入｜一畝田手工拉麵' },
    },
    {
      path: '/admin',
      component: AdminLayout,
      meta: { requiresAuth: true },
      redirect: () => {
        const authStore = useAuthStore();
        return authStore.getFirstAccessibleAdminPath();
      },
      children: [
        {
          path: 'kitchen',
          name: 'admin-kitchen',
          component: KitchenBoardView,
          meta: {
            requiresAuth: true,
            requiredPermissions: ['KITCHEN_VIEW'],
            title: '廚房出餐看板｜後台管理',
          },
        },
        {
          path: 'menu',
          name: 'admin-menu',
          component: MenuManageView,
          meta: {
            requiresAuth: true,
            requiredPermissions: ['MENU_VIEW'],
            title: '菜單與規格管理｜後台管理',
          },
        },
        {
          path: 'tables',
          name: 'admin-tables',
          component: TableManageView,
          meta: {
            requiresAuth: true,
            requiredPermissions: ['TABLE_VIEW'],
            title: '餐桌與 QR 碼管理｜後台管理',
          },
        },
        {
          path: 'permissions',
          name: 'admin-permissions',
          component: PermissionManageView,
          meta: {
            requiresAuth: true,
            requiredPermissions: ['ROLE_MANAGE', 'USER_MANAGE'],
            title: '權限與帳號設定｜後台管理',
          },
        },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/menu?table=T01',
    },
  ],
});

router.beforeEach(async (to) => {
  if (to.meta.title) {
    document.title = to.meta.title;
  }
  const authStore = useAuthStore();
  if (to.meta.requiresAuth && !authStore.isAuthenticated) {
    return {
      name: 'admin-login',
      query: { redirect: to.fullPath },
    };
  }
  if (to.meta.requiresAuth && authStore.isAuthenticated && authStore.permissions.length === 0) {
    const valid = await authStore.verifySession();
    if (!valid) {
      return { name: 'admin-login', query: { redirect: to.fullPath } };
    }
  }
  if (to.name === 'admin-login' && authStore.isAuthenticated) {
    return authStore.getFirstAccessibleAdminPath();
  }
  if (to.meta.requiredPermissions && to.meta.requiredPermissions.length > 0) {
    if (!authStore.hasAnyPermission(to.meta.requiredPermissions)) {
      const fallback = authStore.getFirstAccessibleAdminPath();
      if (fallback !== to.path) {
        return fallback;
      }
    }
  }
  return true;
});

export default router;
