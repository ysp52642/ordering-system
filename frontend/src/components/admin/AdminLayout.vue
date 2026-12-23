<script setup lang="ts">
import { onMounted } from 'vue';
import { RouterLink, RouterView, useRouter } from 'vue-router';
import { useAuthStore } from '@/stores/auth';

const router = useRouter();
const authStore = useAuthStore();

async function handleLogout() {
  authStore.logout();
  await router.push({ name: 'admin-login' });
}

onMounted(() => {
  authStore.verifySession();
});
</script>

<template>
  <div class="admin-shell">
    <aside class="admin-shell__sidebar">
      <div class="admin-shell__brand">
        <span class="admin-shell__logo">ADMIN</span>
        <div>
          <h1 class="admin-shell__title">一畝田手工拉麵</h1>
          <p class="admin-shell__sub">營運管理後台</p>
        </div>
      </div>

      <nav class="admin-shell__nav" aria-label="後台導覽">
        <RouterLink
          v-if="authStore.hasPermission('KITCHEN_VIEW')"
          to="/admin/kitchen"
          class="admin-shell__link"
          active-class="admin-shell__link--active"
        >
          廚房出餐看板
        </RouterLink>
        <RouterLink
          v-if="authStore.hasPermission('MENU_VIEW')"
          to="/admin/menu"
          class="admin-shell__link"
          active-class="admin-shell__link--active"
        >
          菜單與規格管理
        </RouterLink>
        <RouterLink
          v-if="authStore.hasPermission('TABLE_VIEW')"
          to="/admin/tables"
          class="admin-shell__link"
          active-class="admin-shell__link--active"
        >
          餐桌與 QR 碼管理
        </RouterLink>
        <RouterLink
          v-if="authStore.hasAnyPermission(['ROLE_MANAGE', 'USER_MANAGE'])"
          to="/admin/permissions"
          class="admin-shell__link"
          active-class="admin-shell__link--active"
        >
          權限與帳號設定
        </RouterLink>
        <RouterLink to="/menu?table=T01" class="admin-shell__link admin-shell__link--customer">
          開啟顧客點餐頁 ↗
        </RouterLink>
      </nav>

      <div class="admin-shell__account">
        <div class="admin-shell__user">
          <strong class="admin-shell__user-name">{{ authStore.user?.displayName || '系統管理員' }}</strong>
          <span class="admin-shell__user-role">
            {{ authStore.user?.roleName || authStore.user?.role || 'ADMIN' }} · @{{ authStore.user?.username || 'admin' }}
          </span>
        </div>
        <button type="button" class="admin-shell__logout" @click="handleLogout">登出</button>
      </div>
    </aside>

    <main class="admin-shell__content">
      <RouterView />
    </main>
  </div>
</template>

<style lang="scss" scoped>
.admin-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;

  @include respond-to(lg) {
    flex-direction: row;
  }

  &__sidebar {
    background-color: $color-ink;
    color: $color-bg;
    padding: $space-md;
    display: flex;
    flex-direction: column;
    gap: $space-md;

    @include respond-to(lg) {
      width: 260px;
      flex-shrink: 0;
      min-height: 100vh;
      position: sticky;
      top: 0;
      height: 100vh;
      padding: $space-lg $space-md;
    }
  }

  &__brand {
    display: flex;
    align-items: center;
    gap: $space-sm;
  }

  &__logo {
    padding: 6px 9px;
    border-radius: $radius-sm;
    background-color: $color-primary;
    color: #ffffff;
    font-size: 0.72rem;
    font-weight: 700;
    letter-spacing: 0.1em;
  }

  &__title {
    font-family: $font-display;
    font-size: 1.15rem;
    color: #ffffff;
  }

  &__sub {
    font-size: 0.76rem;
    color: rgba($color-bg, 0.65);
  }

  &__nav {
    display: flex;
    flex-wrap: wrap;
    gap: $space-xs;

    @include respond-to(lg) {
      flex-direction: column;
      flex: 1;
    }
  }

  &__link {
    padding: 10px 14px;
    border-radius: $radius-sm;
    color: rgba($color-bg, 0.82);
    font-size: 0.92rem;
    font-weight: 600;
    transition: background-color $transition-fast, color $transition-fast;

    &:hover {
      background-color: rgba(255, 255, 255, 0.08);
      color: #ffffff;
    }

    &--active {
      background-color: $color-primary;
      color: #ffffff;

      &:hover {
        background-color: $color-primary-dark;
      }
    }

    &--customer {
      border: 1px dashed rgba($color-bg, 0.25);

      @include respond-to(lg) {
        margin-top: $space-sm;
      }
    }
  }

  &__account {
    @include flex-between;
    gap: $space-sm;
    padding-top: $space-sm;
    border-top: 1px solid rgba(255, 255, 255, 0.12);
  }

  &__user {
    display: flex;
    flex-direction: column;
    min-width: 0;
  }

  &__user-name {
    font-size: 0.88rem;
    color: #ffffff;
  }

  &__user-role {
    font-size: 0.74rem;
    color: rgba($color-bg, 0.65);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  &__logout {
    padding: 6px 12px;
    border: 1px solid rgba(255, 255, 255, 0.25);
    border-radius: $radius-sm;
    background: transparent;
    color: $color-bg;
    font-size: 0.82rem;
    cursor: pointer;
    flex-shrink: 0;

    &:hover {
      background-color: rgba(255, 255, 255, 0.12);
    }
  }

  &__content {
    flex: 1;
    padding: $space-lg $space-md;
    min-width: 0;

    @include respond-to(md) {
      padding: $space-xl $space-lg;
    }
  }
}
</style>
