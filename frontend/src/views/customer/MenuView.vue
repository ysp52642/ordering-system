<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue';
import { useRoute, useRouter, RouterLink } from 'vue-router';
import { publicApi } from '@/api/publicApi';
import { useCartStore } from '@/stores/cart';
import type { MenuCategory, MenuItem } from '@/types/menu';
import type { SelectedOption } from '@/types/order';
import type { DiningTable } from '@/types/table';
import ItemOptionModal from '@/components/customer/ItemOptionModal.vue';
import CartDrawer from '@/components/customer/CartDrawer.vue';

const route = useRoute();
const router = useRouter();
const cartStore = useCartStore();

const categories = ref<MenuCategory[]>([]);
const menuItems = ref<MenuItem[]>([]);
const availableTables = ref<DiningTable[]>([]);
const currentTable = ref<DiningTable | null>(null);

const activeCategoryId = ref<number | 'ALL'>('ALL');
const searchKeyword = ref('');
const loading = ref(true);
const errorMessage = ref('');

const selectedItem = ref<MenuItem | null>(null);
const optionModalOpen = ref(false);
const cartDrawerOpen = ref(false);
const toastMessage = ref('');

let toastTimer: number | null = null;

function showToast(msg: string) {
  toastMessage.value = msg;
  if (toastTimer !== null) {
    window.clearTimeout(toastTimer);
  }
  toastTimer = window.setTimeout(() => {
    toastMessage.value = '';
  }, 2400);
}

const filteredItems = computed(() => {
  const kw = searchKeyword.value.trim().toLowerCase();
  return menuItems.value.filter((item) => {
    const matchCategory = activeCategoryId.value === 'ALL' || item.categoryId === activeCategoryId.value;
    const matchKeyword =
      !kw ||
      item.name.toLowerCase().includes(kw) ||
      (item.description && item.description.toLowerCase().includes(kw));
    return matchCategory && matchKeyword;
  });
});

async function resolveTable(codeFromQuery: string) {
  const targetCode = codeFromQuery || cartStore.tableCode || 'T01';
  try {
    const table = await publicApi.getTable(targetCode);
    currentTable.value = table;
    cartStore.setTableCode(table.tableCode);
  } catch (err) {
    currentTable.value = null;
    errorMessage.value = err instanceof Error ? err.message : '無法識別餐桌資訊';
  }
}

async function loadInitialData() {
  loading.value = true;
  errorMessage.value = '';
  try {
    const [menuRes, tablesRes] = await Promise.all([
      publicApi.getMenu(),
      publicApi.listTables(),
    ]);
    categories.value = menuRes.categories;
    menuItems.value = menuRes.items;
    availableTables.value = tablesRes.filter((t) => t.status !== 'INACTIVE');

    const queryTable = typeof route.query.table === 'string' ? route.query.table : '';
    await resolveTable(queryTable);
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '菜單載入失敗，請確認後端服務已啟動';
  } finally {
    loading.value = false;
  }
}

function handleTableChange(event: Event) {
  const nextCode = (event.target as HTMLSelectElement).value;
  if (!nextCode) return;
  router.replace({ name: 'customer-menu', query: { table: nextCode } });
}

function openItemModal(item: MenuItem) {
  selectedItem.value = item;
  optionModalOpen.value = true;
}

function handleAddToCart(payload: {
  item: MenuItem;
  selectedOptions: SelectedOption[];
  quantity: number;
  itemNote: string;
}) {
  cartStore.addItem(payload.item, payload.selectedOptions, payload.quantity, payload.itemNote);
  optionModalOpen.value = false;
  showToast(`已加入「${payload.item.name}」× ${payload.quantity}`);
}

watch(
  () => route.query.table,
  (nextTable) => {
    if (typeof nextTable === 'string' && nextTable.trim()) {
      resolveTable(nextTable);
    }
  }
);

onMounted(loadInitialData);
</script>

<template>
  <div class="menu-page">
    <header class="menu-page__header">
      <div class="menu-page__header-inner">
        <div class="menu-page__brand">
          <span class="menu-page__brand-badge">手作麵食</span>
          <div>
            <h1 class="menu-page__brand-title">一畝田手工拉麵</h1>
            <p class="menu-page__brand-sub">手作麵食 · 傳統美味 · 掃碼點餐</p>
          </div>
        </div>

        <div class="menu-page__header-tools">
          <div class="menu-page__table-picker">
            <label for="table-select" class="menu-page__table-label">目前桌號</label>
            <select
              id="table-select"
              :value="cartStore.tableCode"
              class="menu-page__table-select"
              @change="handleTableChange"
            >
              <option v-for="tbl in availableTables" :key="tbl.id" :value="tbl.tableCode">
                {{ tbl.tableCode }} · {{ tbl.tableName }}
              </option>
            </select>
          </div>

          <RouterLink to="/admin/kitchen" class="menu-page__admin-link">後台管理</RouterLink>
        </div>
      </div>
    </header>

    <section class="menu-page__controls">
      <div class="menu-page__controls-inner">
        <nav class="menu-page__categories" aria-label="餐點分類">
          <button
            type="button"
            class="menu-page__cat-btn"
            :class="{ 'menu-page__cat-btn--active': activeCategoryId === 'ALL' }"
            @click="activeCategoryId = 'ALL'"
          >
            全部餐點 ({{ menuItems.length }})
          </button>
          <button
            v-for="cat in categories"
            :key="cat.id"
            type="button"
            class="menu-page__cat-btn"
            :class="{ 'menu-page__cat-btn--active': activeCategoryId === cat.id }"
            @click="activeCategoryId = cat.id"
          >
            {{ cat.name }}
          </button>
        </nav>

        <div class="menu-page__search">
          <input
            v-model="searchKeyword"
            type="search"
            class="menu-page__search-input"
            placeholder="搜尋餐點名稱或食材..."
          />
        </div>
      </div>
    </section>

    <main class="menu-page__main">
      <div v-if="currentTable" class="menu-page__table-banner">
        <span>
          歡迎入座 <strong>{{ currentTable.tableCode }}（{{ currentTable.tableName }}）</strong>，容納
          {{ currentTable.capacity }} 位。選擇餐點後可直接調整客製化規格。
        </span>
      </div>

      <div v-if="errorMessage" class="menu-page__alert">
        <p>{{ errorMessage }}</p>
        <button type="button" class="menu-page__retry-btn" @click="loadInitialData">重新載入</button>
      </div>

      <div v-if="loading" class="menu-page__loading">
        <div v-for="n in 6" :key="n" class="menu-page__skeleton" />
      </div>

      <div v-else-if="filteredItems.length === 0" class="menu-page__empty">
        <p>目前沒有符合條件的餐點，請切換分類或清除搜尋關鍵字。</p>
      </div>

      <div v-else class="menu-page__grid">
        <article
          v-for="item in filteredItems"
          :key="item.id"
          class="dish-card"
          @click="openItemModal(item)"
        >
          <div v-if="item.imageUrl" class="dish-card__media">
            <img
              :src="item.imageUrl"
              :alt="item.name"
              loading="lazy"
              class="dish-card__img"
            />
            <span class="dish-card__category-pill">{{ item.categoryName }}</span>
          </div>

          <div class="dish-card__content">
            <span v-if="!item.imageUrl" class="dish-card__inline-cat">{{ item.categoryName }}</span>
            <h2 class="dish-card__title">{{ item.name }}</h2>
            <p class="dish-card__desc">{{ item.description || '主廚精選現做料理。' }}</p>

            <div v-if="item.optionsSchema && item.optionsSchema.length > 0" class="dish-card__options">
              <span
                v-for="group in item.optionsSchema"
                :key="group.groupId"
                class="dish-card__option-chip"
              >
                {{ group.name }}
              </span>
            </div>

            <div class="dish-card__footer">
              <span class="dish-card__price">NT$ {{ Number(item.basePrice).toFixed(0) }}</span>
              <button
                type="button"
                class="dish-card__add-btn"
                @click.stop="openItemModal(item)"
              >
                選購規格
              </button>
            </div>
          </div>
        </article>
      </div>
    </main>

    <Transition name="toast-slide">
      <div v-if="toastMessage" class="menu-page__toast" role="status">{{ toastMessage }}</div>
    </Transition>

    <div v-if="!cartStore.isEmpty" class="menu-page__cart-bar">
      <button type="button" class="menu-page__cart-trigger" @click="cartDrawerOpen = true">
        <span class="menu-page__cart-count">{{ cartStore.totalCount }}</span>
        <span class="menu-page__cart-label">檢視購物車並送出訂單</span>
        <strong class="menu-page__cart-total">NT$ {{ cartStore.totalAmount.toFixed(0) }}</strong>
      </button>
    </div>

    <ItemOptionModal
      :item="selectedItem"
      :visible="optionModalOpen"
      @close="optionModalOpen = false"
      @confirm="handleAddToCart"
    />

    <CartDrawer :visible="cartDrawerOpen" @close="cartDrawerOpen = false" />
  </div>
</template>

<style lang="scss" scoped>
.menu-page {
  min-height: 100vh;
  padding-bottom: 104px;

  &__header {
    position: sticky;
    top: 0;
    z-index: $z-header;
    background-color: rgba($color-surface, 0.94);
    backdrop-filter: blur(8px);
    border-bottom: 1px solid $color-border;
  }

  &__header-inner {
    max-width: 1180px;
    margin: 0 auto;
    padding: $space-sm $space-md;
    @include flex-between;
    flex-wrap: wrap;
    gap: $space-sm;

    @include respond-to(md) {
      padding: $space-md $space-lg;
    }
  }

  &__brand {
    display: flex;
    align-items: center;
    gap: $space-sm;
  }

  &__brand-badge {
    @include flex-center;
    padding: 6px 10px;
    border-radius: $radius-sm;
    background-color: $color-ink;
    color: $color-bg;
    font-family: $font-display;
    font-size: 0.72rem;
    letter-spacing: 0.14em;
  }

  &__brand-title {
    font-family: $font-display;
    font-size: 1.32rem;
    line-height: 1.2;
    color: $color-ink;
  }

  &__brand-sub {
    font-size: 0.78rem;
    color: $color-ink-muted;
  }

  &__header-tools {
    display: flex;
    align-items: center;
    gap: $space-sm;
    flex-wrap: wrap;
  }

  &__table-picker {
    display: flex;
    align-items: center;
    gap: $space-xs;
    padding: 4px 10px;
    border: 1px solid $color-border-strong;
    border-radius: $radius-pill;
    background-color: $color-bg;
  }

  &__table-label {
    font-size: 0.78rem;
    color: $color-ink-secondary;
    white-space: nowrap;
  }

  &__table-select {
    border: none;
    background: transparent;
    color: $color-primary-dark;
    font-weight: 700;
    font-size: 0.88rem;
    cursor: pointer;

    &:focus {
      outline: none;
    }
  }

  &__admin-link {
    @include button-secondary;
    padding: 7px 14px;
    font-size: 0.84rem;
  }

  &__controls {
    background-color: $color-surface;
    border-bottom: 1px solid $color-border;
  }

  &__controls-inner {
    max-width: 1180px;
    margin: 0 auto;
    padding: $space-sm $space-md;
    display: flex;
    flex-direction: column;
    gap: $space-sm;

    @include respond-to(md) {
      padding: $space-sm $space-lg;
      flex-direction: row;
      align-items: center;
      justify-content: space-between;
    }
  }

  &__categories {
    display: flex;
    align-items: center;
    gap: $space-xs;
    overflow-x: auto;
    padding-bottom: 2px;
  }

  &__cat-btn {
    padding: 7px 16px;
    border: 1px solid $color-border;
    border-radius: $radius-pill;
    background-color: $color-bg;
    color: $color-ink-secondary;
    font-size: 0.88rem;
    font-weight: 600;
    white-space: nowrap;
    cursor: pointer;
    transition: all $transition-fast;

    &:hover {
      border-color: $color-primary;
      color: $color-primary;
    }

    &--active {
      border-color: $color-primary;
      background-color: $color-primary;
      color: #ffffff;

      &:hover {
        color: #ffffff;
      }
    }
  }

  &__search {
    width: 100%;

    @include respond-to(md) {
      width: 260px;
    }
  }

  &__search-input {
    @include input-field;
    padding: 8px 14px;
    border-radius: $radius-pill;
  }

  &__main {
    max-width: 1180px;
    margin: 0 auto;
    padding: $space-lg $space-md;

    @include respond-to(md) {
      padding: $space-lg;
    }
  }

  &__table-banner {
    margin-bottom: $space-lg;
    padding: $space-sm $space-md;
    border-left: 4px solid $color-primary;
    border-radius: $radius-sm;
    background-color: $color-primary-light;
    color: $color-ink;
    font-size: 0.9rem;
  }

  &__alert {
    @include flex-between;
    gap: $space-md;
    margin-bottom: $space-lg;
    padding: $space-md;
    border-radius: $radius-md;
    background-color: $color-danger-bg;
    color: $color-danger;
    font-weight: 600;
  }

  &__retry-btn {
    @include button-secondary;
    padding: 6px 12px;
    font-size: 0.84rem;
  }

  &__loading {
    display: grid;
    grid-template-columns: 1fr;
    gap: $space-lg;

    @include respond-to(sm) {
      grid-template-columns: repeat(2, 1fr);
    }

    @include respond-to(lg) {
      grid-template-columns: repeat(3, 1fr);
    }
  }

  &__skeleton {
    height: 320px;
    border-radius: $radius-md;
    background: linear-gradient(90deg, $color-surface-muted 25%, $color-bg 50%, $color-surface-muted 75%);
    background-size: 200% 100%;
    animation: shimmer 1.4s infinite;
  }

  &__empty {
    @include card-surface;
    padding: $space-2xl $space-lg;
    text-align: center;
    color: $color-ink-muted;
  }

  &__grid {
    display: grid;
    grid-template-columns: 1fr;
    gap: $space-lg;

    @include respond-to(sm) {
      grid-template-columns: repeat(2, 1fr);
    }

    @include respond-to(lg) {
      grid-template-columns: repeat(3, 1fr);
    }
  }

  &__toast {
    position: fixed;
    left: 50%;
    bottom: 92px;
    transform: translateX(-50%);
    z-index: $z-toast;
    padding: 10px 20px;
    border-radius: $radius-pill;
    background-color: $color-ink;
    color: #ffffff;
    font-size: 0.88rem;
    font-weight: 600;
    box-shadow: $shadow-md;
  }

  &__cart-bar {
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    z-index: $z-sticky;
    padding: $space-sm $space-md $space-md;
    background: linear-gradient(to top, rgba($color-bg, 0.98) 70%, rgba($color-bg, 0));
    display: flex;
    justify-content: center;
  }

  &__cart-trigger {
    width: 100%;
    max-width: 520px;
    @include flex-between;
    gap: $space-md;
    padding: 14px 22px;
    border: none;
    border-radius: $radius-pill;
    background-color: $color-primary;
    color: #ffffff;
    box-shadow: $shadow-lg;
    cursor: pointer;
    transition: background-color $transition-fast, transform $transition-fast;

    &:hover {
      background-color: $color-primary-dark;
      transform: translateY(-1px);
    }
  }

  &__cart-count {
    @include flex-center;
    min-width: 28px;
    height: 28px;
    padding: 0 8px;
    border-radius: $radius-pill;
    background-color: rgba(255, 255, 255, 0.22);
    font-weight: 700;
  }

  &__cart-label {
    font-weight: 700;
    font-size: 0.96rem;
  }

  &__cart-total {
    font-size: 1.08rem;
  }
}

.dish-card {
  @include card-surface;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  cursor: pointer;
  transition: transform $transition-base, box-shadow $transition-base, border-color $transition-fast;

  &:hover {
    transform: translateY(-3px);
    box-shadow: $shadow-md;
    border-color: $color-border-strong;
  }

  &__media {
    position: relative;
    height: 196px;
    background-color: $color-surface-muted;
    overflow: hidden;
  }

  &__img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    transition: transform 360ms ease;

    .dish-card:hover & {
      transform: scale(1.04);
    }
  }

  &__placeholder {
    @include flex-center;
    width: 100%;
    height: 100%;
    font-family: $font-display;
    font-size: 3rem;
    color: $color-primary;
    background-color: $color-primary-light;
  }

  &__category-pill {
    position: absolute;
    top: $space-sm;
    left: $space-sm;
    padding: 3px 10px;
    border-radius: $radius-pill;
    background-color: rgba(31, 26, 23, 0.75);
    color: #ffffff;
    font-size: 0.74rem;
    font-weight: 600;
  }

  &__content {
    flex: 1;
    padding: $space-md;
    display: flex;
    flex-direction: column;
    gap: $space-xs;
  }

  &__inline-cat {
    width: fit-content;
    padding: 2px 10px;
    border-radius: $radius-pill;
    background-color: $color-primary-light;
    color: $color-primary-dark;
    font-size: 0.74rem;
    font-weight: 700;
  }

  &__title {
    font-size: 1.1rem;
    font-weight: 700;
    color: $color-ink;
  }

  &__desc {
    @include line-clamp(2);
    font-size: 0.87rem;
    color: $color-ink-secondary;
  }

  &__options {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    margin-top: $space-2xs;
  }

  &__option-chip {
    font-size: 0.74rem;
    padding: 2px 8px;
    border-radius: $radius-sm;
    background-color: $color-surface-muted;
    color: $color-ink-secondary;
  }

  &__footer {
    margin-top: auto;
    padding-top: $space-sm;
    @include flex-between;
    border-top: 1px dashed $color-border;
  }

  &__price {
    font-size: 1.15rem;
    font-weight: 700;
    color: $color-primary;
  }

  &__add-btn {
    @include button-primary;
    padding: 7px 14px;
    font-size: 0.85rem;
    border-radius: $radius-pill;
  }
}

@keyframes shimmer {
  0% {
    background-position: 200% 0;
  }
  100% {
    background-position: -200% 0;
  }
}

.toast-slide-enter-active,
.toast-slide-leave-active {
  transition: opacity $transition-fast, transform $transition-fast;
}

.toast-slide-enter-from,
.toast-slide-leave-to {
  opacity: 0;
  transform: translate(-50%, 10px);
}
</style>
