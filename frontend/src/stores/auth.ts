import { computed, ref } from 'vue';
import { defineStore } from 'pinia';
import { authApi } from '@/api/authApi';
import { AUTH_TOKEN_KEY } from '@/api/http';
import type { AdminUserProfile, LoginPayload } from '@/types/auth';

const USER_STORAGE_KEY = 'ordering_admin_profile';

function loadSavedUser(): AdminUserProfile | null {
  try {
    const raw = localStorage.getItem(USER_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Partial<AdminUserProfile>;
    if (!parsed.username) return null;
    return {
      id: parsed.id ?? 0,
      username: parsed.username,
      displayName: parsed.displayName ?? parsed.username,
      role: parsed.role ?? 'ADMIN',
      roleName: parsed.roleName ?? parsed.role ?? '管理員',
      permissions: Array.isArray(parsed.permissions) ? parsed.permissions : [],
    };
  } catch {
    return null;
  }
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string>(localStorage.getItem(AUTH_TOKEN_KEY) || '');
  const user = ref<AdminUserProfile | null>(loadSavedUser());
  const loading = ref(false);

  const isAuthenticated = computed(() => Boolean(token.value));
  const permissions = computed<string[]>(() => user.value?.permissions ?? []);

  function hasPermission(code: string): boolean {
    return permissions.value.includes(code);
  }

  function hasAnyPermission(codes: string[]): boolean {
    if (codes.length === 0) return true;
    return codes.some((code) => permissions.value.includes(code));
  }

  function getFirstAccessibleAdminPath(): string {
    if (hasPermission('KITCHEN_VIEW')) return '/admin/kitchen';
    if (hasPermission('MENU_VIEW')) return '/admin/menu';
    if (hasPermission('TABLE_VIEW')) return '/admin/tables';
    if (hasAnyPermission(['ROLE_MANAGE', 'USER_MANAGE'])) return '/admin/permissions';
    return '/menu?table=T01';
  }

  async function login(payload: LoginPayload): Promise<void> {
    loading.value = true;
    try {
      const response = await authApi.login(payload);
      token.value = response.token;
      user.value = response.user;
      localStorage.setItem(AUTH_TOKEN_KEY, response.token);
      localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(response.user));
    } finally {
      loading.value = false;
    }
  }

  async function verifySession(): Promise<boolean> {
    if (!token.value) return false;
    try {
      const profile = await authApi.me();
      user.value = profile;
      localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(profile));
      return true;
    } catch {
      logout();
      return false;
    }
  }

  function logout() {
    token.value = '';
    user.value = null;
    localStorage.removeItem(AUTH_TOKEN_KEY);
    localStorage.removeItem(USER_STORAGE_KEY);
  }

  return {
    token,
    user,
    loading,
    isAuthenticated,
    permissions,
    hasPermission,
    hasAnyPermission,
    getFirstAccessibleAdminPath,
    login,
    verifySession,
    logout,
  };
});
