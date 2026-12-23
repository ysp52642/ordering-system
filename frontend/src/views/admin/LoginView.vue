<script setup lang="ts">
import { ref } from 'vue';
import { useRoute, useRouter, RouterLink } from 'vue-router';
import { useAuthStore } from '@/stores/auth';

const route = useRoute();
const router = useRouter();
const authStore = useAuthStore();

const username = ref('admin');
const password = ref('');
const errorMessage = ref('');

async function handleSubmit() {
  if (!username.value.trim() || !password.value) {
    errorMessage.value = '請輸入管理員帳號與密碼';
    return;
  }
  errorMessage.value = '';
  try {
    await authStore.login({
      username: username.value.trim(),
      password: password.value,
    });
    const redirect =
      typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/admin')
        ? route.query.redirect
        : authStore.getFirstAccessibleAdminPath();
    await router.push(redirect);
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '登入失敗，請確認帳號密碼';
  }
}

function fillDemoCredentials(account: string) {
  username.value = account;
  password.value = 'admin123';
}
</script>

<template>
  <div class="login-page">
    <div class="login-page__card">
      <div class="login-page__header">
        <span class="login-page__badge">BISTRO ADMIN</span>
        <h1 class="login-page__title">營運後台登入</h1>
        <p class="login-page__subtitle">請輸入員工憑證以存取依角色授權的後台管理功能</p>
      </div>

      <form class="login-page__form" @submit.prevent="handleSubmit">
        <div class="login-page__field">
          <label for="admin-username" class="login-page__label">員工帳號</label>
          <input
            id="admin-username"
            v-model="username"
            type="text"
            autocomplete="username"
            required
            class="login-page__input"
            placeholder="請輸入帳號"
          />
        </div>

        <div class="login-page__field">
          <label for="admin-password" class="login-page__label">登入密碼</label>
          <input
            id="admin-password"
            v-model="password"
            type="password"
            autocomplete="current-password"
            required
            class="login-page__input"
            placeholder="請輸入密碼"
          />
        </div>

        <p v-if="errorMessage" class="login-page__error">{{ errorMessage }}</p>

        <button type="submit" class="login-page__submit" :disabled="authStore.loading">
          {{ authStore.loading ? '驗證中...' : '登入後台系統' }}
        </button>
      </form>

      <div class="login-page__demo">
        <p class="login-page__demo-title">測試帳號快速填入（預設密碼皆為 <code>admin123</code>）：</p>
        <div class="login-page__demo-btns">
          <button type="button" class="login-page__demo-btn" @click="fillDemoCredentials('admin')">
            admin（超級管理員）
          </button>
          <button type="button" class="login-page__demo-btn" @click="fillDemoCredentials('manager')">
            manager（門市店長）
          </button>
          <button type="button" class="login-page__demo-btn" @click="fillDemoCredentials('chef')">
            chef（廚房人員）
          </button>
        </div>
      </div>

      <div class="login-page__footer">
        <RouterLink to="/menu?table=T01" class="login-page__back">← 返回顧客點餐畫面</RouterLink>
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.login-page {
  min-height: 100vh;
  @include flex-center;
  padding: $space-lg $space-md;
  background: radial-gradient(circle at top right, $color-primary-light 0%, $color-bg 58%);

  &__card {
    @include card-surface;
    width: 100%;
    max-width: 440px;
    padding: $space-xl $space-lg;
    box-shadow: $shadow-md;
    display: flex;
    flex-direction: column;
    gap: $space-lg;
  }

  &__header {
    display: flex;
    flex-direction: column;
    gap: $space-xs;
  }

  &__badge {
    width: fit-content;
    padding: 4px 10px;
    border-radius: $radius-sm;
    background-color: $color-ink;
    color: $color-bg;
    font-size: 0.72rem;
    font-weight: 700;
    letter-spacing: 0.12em;
  }

  &__title {
    font-family: $font-display;
    font-size: 1.65rem;
    color: $color-ink;
  }

  &__subtitle {
    font-size: 0.88rem;
    color: $color-ink-secondary;
  }

  &__form {
    display: flex;
    flex-direction: column;
    gap: $space-md;
  }

  &__field {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }

  &__label {
    font-size: 0.88rem;
    font-weight: 600;
    color: $color-ink;
  }

  &__input {
    @include input-field;
  }

  &__error {
    padding: $space-xs $space-sm;
    border-radius: $radius-sm;
    background-color: $color-danger-bg;
    color: $color-danger;
    font-size: 0.86rem;
    font-weight: 600;
  }

  &__submit {
    @include button-primary;
    width: 100%;
    padding: 12px 18px;
  }

  &__demo {
    padding: $space-sm $space-md;
    border-radius: $radius-sm;
    background-color: $color-surface-muted;
    display: flex;
    flex-direction: column;
    gap: $space-xs;
  }

  &__demo-title {
    font-size: 0.8rem;
    color: $color-ink-secondary;

    code {
      font-family: $font-mono;
      font-weight: 700;
      color: $color-ink;
    }
  }

  &__demo-btns {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  &__demo-btn {
    padding: 4px 10px;
    border: 1px solid $color-border-strong;
    border-radius: $radius-pill;
    background-color: $color-surface;
    color: $color-primary-dark;
    font-size: 0.78rem;
    font-weight: 600;
    cursor: pointer;

    &:hover {
      border-color: $color-primary;
      background-color: $color-primary-light;
    }
  }

  &__footer {
    text-align: center;
  }

  &__back {
    font-size: 0.86rem;
    color: $color-ink-muted;

    &:hover {
      color: $color-primary;
    }
  }
}
</style>
