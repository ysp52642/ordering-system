<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { adminApi } from '@/api/adminApi';
import { useAuthStore } from '@/stores/auth';
import type {
  MenuCategory,
  MenuItem,
  MenuItemUpsertPayload,
  OptionGroup,
} from '@/types/menu';

const authStore = useAuthStore();
const canManageMenu = computed(() => authStore.hasPermission('MENU_MANAGE'));

const categories = ref<MenuCategory[]>([]);
const items = ref<MenuItem[]>([]);
const filterCategoryId = ref<number | 'ALL'>('ALL');
const loading = ref(true);
const errorMessage = ref('');
const togglingId = ref<number | null>(null);

const modalOpen = ref(false);
const editingId = ref<number | null>(null);
const saving = ref(false);
const formError = ref('');
const showJsonPreview = ref(false);

const form = ref<MenuItemUpsertPayload>({
  categoryId: 1,
  name: '',
  description: '',
  basePrice: 100,
  imageUrl: '',
  optionsSchema: [],
  available: true,
  sortOrder: 0,
});

const filteredItems = computed(() => {
  if (filterCategoryId.value === 'ALL') return items.value;
  return items.value.filter((item) => item.categoryId === filterCategoryId.value);
});

const formattedJsonSchema = computed(() => JSON.stringify(form.value.optionsSchema, null, 2));

async function loadData() {
  loading.value = true;
  errorMessage.value = '';
  try {
    const [cats, menuItems] = await Promise.all([
      adminApi.listCategories(),
      adminApi.listMenuItems(),
    ]);
    categories.value = cats;
    items.value = menuItems;
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '載入菜單資料失敗';
  } finally {
    loading.value = false;
  }
}

function openCreateModal() {
  editingId.value = null;
  formError.value = '';
  showJsonPreview.value = false;
  form.value = {
    categoryId: categories.value[0]?.id ?? 1,
    name: '',
    description: '',
    basePrice: 150,
    imageUrl: '',
    optionsSchema: [],
    available: true,
    sortOrder: items.value.length + 1,
  };
  modalOpen.value = true;
}

function openEditModal(item: MenuItem) {
  editingId.value = item.id;
  formError.value = '';
  showJsonPreview.value = false;
  form.value = {
    categoryId: item.categoryId,
    name: item.name,
    description: item.description || '',
    basePrice: Number(item.basePrice),
    imageUrl: item.imageUrl || '',
    optionsSchema: JSON.parse(JSON.stringify(item.optionsSchema || [])) as OptionGroup[],
    available: item.available,
    sortOrder: item.sortOrder,
  };
  modalOpen.value = true;
}

function addOptionGroup() {
  const index = form.value.optionsSchema.length + 1;
  form.value.optionsSchema.push({
    groupId: `group_${index}`,
    name: `規格群組 ${index}`,
    type: 'SINGLE',
    required: false,
    choices: [
      {
        choiceId: `choice_${index}_1`,
        name: '標準',
        priceDelta: 0,
      },
    ],
  });
}

function removeOptionGroup(groupIdx: number) {
  form.value.optionsSchema.splice(groupIdx, 1);
}

function addChoice(groupIdx: number) {
  const group = form.value.optionsSchema[groupIdx];
  if (!group) return;
  const nextIdx = group.choices.length + 1;
  group.choices.push({
    choiceId: `${group.groupId}_opt_${nextIdx}`,
    name: `選項 ${nextIdx}`,
    priceDelta: 0,
  });
}

function removeChoice(groupIdx: number, choiceIdx: number) {
  const group = form.value.optionsSchema[groupIdx];
  if (!group || group.choices.length <= 1) return;
  group.choices.splice(choiceIdx, 1);
}

async function handleSave() {
  if (!form.value.name.trim()) {
    formError.value = '請輸入餐點名稱';
    return;
  }
  if (form.value.basePrice < 0) {
    formError.value = '基本售價不可為負數';
    return;
  }
  for (const group of form.value.optionsSchema) {
    if (!group.groupId.trim() || !group.name.trim()) {
      formError.value = '每個規格群組皆須填寫代碼與名稱';
      return;
    }
    if (group.choices.length === 0) {
      formError.value = `規格群組「${group.name}」至少需包含一個選項`;
      return;
    }
    for (const choice of group.choices) {
      if (!choice.choiceId.trim() || !choice.name.trim()) {
        formError.value = `規格群組「${group.name}」內有空白的選項代碼或名稱`;
        return;
      }
    }
  }

  saving.value = true;
  formError.value = '';
  try {
    if (editingId.value === null) {
      const created = await adminApi.createMenuItem(form.value);
      items.value.push(created);
    } else {
      const updated = await adminApi.updateMenuItem(editingId.value, form.value);
      items.value = items.value.map((i) => (i.id === updated.id ? updated : i));
    }
    modalOpen.value = false;
  } catch (err) {
    formError.value = err instanceof Error ? err.message : '儲存餐點失敗';
  } finally {
    saving.value = false;
  }
}

async function toggleAvailable(item: MenuItem) {
  togglingId.value = item.id;
  errorMessage.value = '';
  try {
    const updated = await adminApi.toggleMenuItemAvailability(item.id, !item.available);
    items.value = items.value.map((i) => (i.id === updated.id ? updated : i));
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '切換上下架狀態失敗';
  } finally {
    togglingId.value = null;
  }
}

async function removeItem(item: MenuItem) {
  const confirmed = window.confirm(`確定要刪除餐點「${item.name}」嗎？（既有歷史訂單的明細快照將完整保留）`);
  if (!confirmed) return;
  errorMessage.value = '';
  try {
    await adminApi.deleteMenuItem(item.id);
    items.value = items.value.filter((i) => i.id !== item.id);
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '刪除餐點失敗';
  }
}

onMounted(loadData);
</script>

<template>
  <div class="menu-manage">
    <header class="menu-manage__header">
      <div>
        <h1 class="menu-manage__title">菜單與 JSON 規格管理</h1>
        <p class="menu-manage__subtitle">管理餐點售價、上下架供應狀態與 PostgreSQL JSONB 客製化選項結構</p>
      </div>
      <button v-if="canManageMenu" type="button" class="menu-manage__add-btn" @click="openCreateModal">
        + 新增餐點
      </button>
    </header>

    <div class="menu-manage__filters">
      <button
        type="button"
        class="menu-manage__filter-btn"
        :class="{ 'menu-manage__filter-btn--active': filterCategoryId === 'ALL' }"
        @click="filterCategoryId = 'ALL'"
      >
        全部分類 ({{ items.length }})
      </button>
      <button
        v-for="cat in categories"
        :key="cat.id"
        type="button"
        class="menu-manage__filter-btn"
        :class="{ 'menu-manage__filter-btn--active': filterCategoryId === cat.id }"
        @click="filterCategoryId = cat.id"
      >
        {{ cat.name }}
      </button>
    </div>

    <p v-if="errorMessage" class="menu-manage__error">{{ errorMessage }}</p>

    <div v-if="loading" class="menu-manage__loading">正在載入菜單清單...</div>

    <div v-else class="menu-manage__table-wrap">
      <table class="menu-table">
        <thead>
          <tr>
            <th>餐點資訊</th>
            <th>分類</th>
            <th>基本售價</th>
            <th>客製規格 (JSONB)</th>
            <th>上下架狀態</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in filteredItems" :key="item.id">
            <td>
              <div class="menu-table__dish">
                <img
                  v-if="item.imageUrl"
                  :src="item.imageUrl"
                  :alt="item.name"
                  class="menu-table__thumb"
                />
                <div v-else class="menu-table__thumb-fallback">{{ item.name.slice(0, 1) }}</div>
                <div>
                  <strong class="menu-table__name">{{ item.name }}</strong>
                  <p class="menu-table__desc">{{ item.description || '—' }}</p>
                </div>
              </div>
            </td>
            <td>{{ item.categoryName }}</td>
            <td class="menu-table__price">NT$ {{ Number(item.basePrice).toFixed(0) }}</td>
            <td>
              <div v-if="item.optionsSchema.length > 0" class="menu-table__schemas">
                <span
                  v-for="g in item.optionsSchema"
                  :key="g.groupId"
                  class="menu-table__schema-tag"
                >
                  {{ g.name }} ({{ g.choices.length }})
                </span>
              </div>
              <span v-else class="menu-table__muted">無客製規格</span>
            </td>
            <td>
              <button
                type="button"
                class="status-switch"
                :class="{ 'status-switch--on': item.available }"
                :disabled="!canManageMenu || togglingId === item.id"
                @click="toggleAvailable(item)"
              >
                <span class="status-switch__knob" />
                <span class="status-switch__text">{{ item.available ? '上架中' : '已下架' }}</span>
              </button>
            </td>
            <td>
              <div v-if="canManageMenu" class="menu-table__actions">
                <button type="button" class="menu-table__edit-btn" @click="openEditModal(item)">
                  編輯
                </button>
                <button type="button" class="menu-table__del-btn" @click="removeItem(item)">
                  刪除
                </button>
              </div>
              <span v-else class="menu-table__muted">僅供檢視</span>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <Teleport to="body">
      <div v-if="modalOpen" class="editor-modal" @click.self="modalOpen = false">
        <div class="editor-modal__dialog" role="dialog" aria-modal="true">
          <header class="editor-modal__header">
            <h2 class="editor-modal__title">{{ editingId === null ? '新增餐點' : '編輯餐點與規格' }}</h2>
            <button type="button" class="editor-modal__close" @click="modalOpen = false">✕</button>
          </header>

          <form class="editor-modal__body" @submit.prevent="handleSave">
            <div class="editor-modal__grid">
              <div class="editor-modal__field">
                <label class="editor-modal__label">餐點名稱 *</label>
                <input v-model="form.name" type="text" required class="editor-modal__input" />
              </div>

              <div class="editor-modal__field">
                <label class="editor-modal__label">所屬分類 *</label>
                <select v-model.number="form.categoryId" class="editor-modal__input">
                  <option v-for="cat in categories" :key="cat.id" :value="cat.id">
                    {{ cat.name }}
                  </option>
                </select>
              </div>

              <div class="editor-modal__field">
                <label class="editor-modal__label">基本售價 (NT$) *</label>
                <input
                  v-model.number="form.basePrice"
                  type="number"
                  min="0"
                  step="1"
                  required
                  class="editor-modal__input"
                />
              </div>

              <div class="editor-modal__field">
                <label class="editor-modal__label">排序權重</label>
                <input v-model.number="form.sortOrder" type="number" class="editor-modal__input" />
              </div>
            </div>

            <div class="editor-modal__field">
              <label class="editor-modal__label">圖片網址 (URL)</label>
              <input
                v-model="form.imageUrl"
                type="url"
                class="editor-modal__input"
                placeholder="https://images.unsplash.com/..."
              />
            </div>

            <div class="editor-modal__field">
              <label class="editor-modal__label">餐點說明</label>
              <textarea v-model="form.description" rows="2" class="editor-modal__input" />
            </div>

            <div class="schema-editor">
              <div class="schema-editor__head">
                <div>
                  <h3 class="schema-editor__title">動態規格編輯器（JSONB options_schema）</h3>
                  <p class="schema-editor__hint">設定單選／複選群組與各選項加價金額</p>
                </div>
                <div class="schema-editor__head-actions">
                  <button
                    type="button"
                    class="schema-editor__toggle-json"
                    @click="showJsonPreview = !showJsonPreview"
                  >
                    {{ showJsonPreview ? '隱藏 JSON 預覽' : '檢視 JSONB 預覽' }}
                  </button>
                  <button type="button" class="schema-editor__add-group" @click="addOptionGroup">
                    + 新增規格群組
                  </button>
                </div>
              </div>

              <pre v-if="showJsonPreview" class="schema-editor__json">{{ formattedJsonSchema }}</pre>

              <p v-if="form.optionsSchema.length === 0" class="schema-editor__empty">
                尚未設定任何客製化規格，顧客將可直接以基本售價加入購物車。
              </p>

              <div
                v-for="(group, gIdx) in form.optionsSchema"
                :key="gIdx"
                class="schema-editor__group"
              >
                <div class="schema-editor__group-row">
                  <input
                    v-model="group.groupId"
                    type="text"
                    class="editor-modal__input"
                    placeholder="群組代碼 (如 spiciness)"
                  />
                  <input
                    v-model="group.name"
                    type="text"
                    class="editor-modal__input"
                    placeholder="顯示名稱 (如 辣度)"
                  />
                  <select v-model="group.type" class="editor-modal__input">
                    <option value="SINGLE">單選 (SINGLE)</option>
                    <option value="MULTIPLE">複選 (MULTIPLE)</option>
                  </select>
                  <label class="schema-editor__checkbox">
                    <input v-model="group.required" type="checkbox" />
                    <span>必選</span>
                  </label>
                  <button
                    type="button"
                    class="schema-editor__remove-btn"
                    @click="removeOptionGroup(gIdx)"
                  >
                    刪除群組
                  </button>
                </div>

                <div class="schema-editor__choices">
                  <div
                    v-for="(choice, cIdx) in group.choices"
                    :key="cIdx"
                    class="schema-editor__choice-row"
                  >
                    <input
                      v-model="choice.choiceId"
                      type="text"
                      class="editor-modal__input"
                      placeholder="選項代碼"
                    />
                    <input
                      v-model="choice.name"
                      type="text"
                      class="editor-modal__input"
                      placeholder="選項名稱"
                    />
                    <input
                      v-model.number="choice.priceDelta"
                      type="number"
                      min="0"
                      step="1"
                      class="editor-modal__input"
                      placeholder="加價"
                    />
                    <button
                      type="button"
                      class="schema-editor__choice-del"
                      :disabled="group.choices.length <= 1"
                      @click="removeChoice(gIdx, cIdx)"
                    >
                      ✕
                    </button>
                  </div>
                  <button
                    type="button"
                    class="schema-editor__add-choice"
                    @click="addChoice(gIdx)"
                  >
                    + 新增選項
                  </button>
                </div>
              </div>
            </div>

            <p v-if="formError" class="menu-manage__error">{{ formError }}</p>

            <footer class="editor-modal__footer">
              <button type="button" class="editor-modal__cancel" @click="modalOpen = false">
                取消
              </button>
              <button type="submit" class="editor-modal__save" :disabled="saving">
                {{ saving ? '儲存中...' : '儲存餐點設定' }}
              </button>
            </footer>
          </form>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<style lang="scss" scoped>
.menu-manage {
  display: flex;
  flex-direction: column;
  gap: $space-lg;

  &__header {
    @include flex-between;
    flex-wrap: wrap;
    gap: $space-md;
  }

  &__title {
    font-size: 1.55rem;
    font-weight: 700;
  }

  &__subtitle {
    font-size: 0.88rem;
    color: $color-ink-secondary;
  }

  &__add-btn {
    @include button-primary;
  }

  &__filters {
    display: flex;
    flex-wrap: wrap;
    gap: $space-xs;
  }

  &__filter-btn {
    padding: 7px 14px;
    border: 1px solid $color-border;
    border-radius: $radius-pill;
    background-color: $color-surface;
    color: $color-ink-secondary;
    font-size: 0.86rem;
    font-weight: 600;
    cursor: pointer;

    &--active {
      background-color: $color-ink;
      border-color: $color-ink;
      color: #ffffff;
    }
  }

  &__error {
    padding: $space-sm $space-md;
    border-radius: $radius-sm;
    background-color: $color-danger-bg;
    color: $color-danger;
    font-weight: 600;
  }

  &__loading {
    @include card-surface;
    padding: $space-2xl;
    text-align: center;
    color: $color-ink-muted;
  }

  &__table-wrap {
    @include card-surface;
    overflow-x: auto;
  }
}

.menu-table {
  width: 100%;
  border-collapse: collapse;
  min-width: 780px;

  th,
  td {
    padding: $space-sm $space-md;
    text-align: left;
    border-bottom: 1px solid $color-border;
    vertical-align: middle;
  }

  th {
    background-color: $color-bg;
    font-size: 0.82rem;
    color: $color-ink-secondary;
    font-weight: 700;
  }

  &__dish {
    display: flex;
    align-items: center;
    gap: $space-sm;
  }

  &__thumb {
    width: 52px;
    height: 52px;
    border-radius: $radius-sm;
    object-fit: cover;
    flex-shrink: 0;
  }

  &__thumb-fallback {
    @include flex-center;
    width: 52px;
    height: 52px;
    border-radius: $radius-sm;
    background-color: $color-primary-light;
    color: $color-primary;
    font-weight: 700;
    flex-shrink: 0;
  }

  &__name {
    font-size: 0.94rem;
    color: $color-ink;
  }

  &__desc {
    @include line-clamp(1);
    max-width: 260px;
    font-size: 0.8rem;
    color: $color-ink-muted;
  }

  &__price {
    font-weight: 700;
    color: $color-primary;
    white-space: nowrap;
  }

  &__schemas {
    display: flex;
    flex-wrap: wrap;
    gap: 5px;
  }

  &__schema-tag {
    font-size: 0.74rem;
    padding: 2px 8px;
    border-radius: $radius-sm;
    background-color: $color-surface-muted;
    color: $color-ink-secondary;
  }

  &__muted {
    font-size: 0.8rem;
    color: $color-ink-muted;
  }

  &__actions {
    display: flex;
    gap: $space-xs;
  }

  &__edit-btn {
    @include button-secondary;
    padding: 6px 12px;
    font-size: 0.82rem;
  }

  &__del-btn {
    @include button-danger;
    padding: 6px 12px;
    font-size: 0.82rem;
  }
}

.status-switch {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 4px 6px;
  border: 1px solid $color-border-strong;
  border-radius: $radius-pill;
  background-color: $color-surface-muted;
  color: $color-ink-secondary;
  font-size: 0.8rem;
  font-weight: 600;
  cursor: pointer;

  &__knob {
    width: 14px;
    height: 14px;
    border-radius: $radius-pill;
    background-color: $color-ink-muted;
  }

  &--on {
    border-color: rgba($color-accent, 0.35);
    background-color: $color-accent-light;
    color: $color-accent;

    .status-switch__knob {
      background-color: $color-accent;
    }
  }
}

.editor-modal {
  position: fixed;
  inset: 0;
  z-index: $z-modal;
  background-color: rgba(31, 26, 23, 0.56);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: $space-md;

  &__dialog {
    width: 100%;
    max-width: 780px;
    max-height: 92vh;
    background-color: $color-surface;
    border-radius: $radius-lg;
    box-shadow: $shadow-lg;
    display: flex;
    flex-direction: column;
    overflow: hidden;
  }

  &__header {
    @include flex-between;
    padding: $space-md $space-lg;
    border-bottom: 1px solid $color-border;
    background-color: $color-bg;
  }

  &__title {
    font-size: 1.15rem;
    font-weight: 700;
  }

  &__close {
    border: none;
    background: transparent;
    font-size: 1.1rem;
    cursor: pointer;
  }

  &__body {
    padding: $space-lg;
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: $space-md;
  }

  &__grid {
    display: grid;
    grid-template-columns: 1fr;
    gap: $space-md;

    @include respond-to(sm) {
      grid-template-columns: repeat(2, 1fr);
    }
  }

  &__field {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }

  &__label {
    font-size: 0.85rem;
    font-weight: 600;
  }

  &__input {
    @include input-field;
    padding: 8px 10px;
    font-size: 0.88rem;
  }

  &__footer {
    display: flex;
    justify-content: flex-end;
    gap: $space-sm;
    padding-top: $space-md;
    border-top: 1px solid $color-border;
  }

  &__cancel {
    @include button-secondary;
  }

  &__save {
    @include button-primary;
  }
}

.schema-editor {
  padding: $space-md;
  border: 1px solid $color-border;
  border-radius: $radius-md;
  background-color: $color-bg;
  display: flex;
  flex-direction: column;
  gap: $space-md;

  &__head {
    @include flex-between;
    flex-wrap: wrap;
    gap: $space-sm;
  }

  &__title {
    font-size: 0.96rem;
    font-weight: 700;
  }

  &__hint {
    font-size: 0.78rem;
    color: $color-ink-muted;
  }

  &__head-actions {
    display: flex;
    gap: $space-xs;
    flex-wrap: wrap;
  }

  &__toggle-json {
    @include button-secondary;
    padding: 6px 12px;
    font-size: 0.8rem;
  }

  &__add-group {
    @include button-primary;
    padding: 6px 12px;
    font-size: 0.8rem;
  }

  &__json {
    margin: 0;
    padding: $space-sm $space-md;
    border-radius: $radius-sm;
    background-color: $color-ink;
    color: #e2e8f0;
    font-family: $font-mono;
    font-size: 0.78rem;
    overflow-x: auto;
    max-height: 200px;
  }

  &__empty {
    font-size: 0.86rem;
    color: $color-ink-muted;
  }

  &__group {
    padding: $space-sm;
    border: 1px solid $color-border-strong;
    border-radius: $radius-sm;
    background-color: $color-surface;
    display: flex;
    flex-direction: column;
    gap: $space-sm;
  }

  &__group-row {
    display: grid;
    grid-template-columns: 1fr;
    gap: $space-xs;
    align-items: center;

    @include respond-to(md) {
      grid-template-columns: 1fr 1fr 140px auto auto;
    }
  }

  &__checkbox {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    font-size: 0.84rem;
    white-space: nowrap;
  }

  &__remove-btn {
    @include button-danger;
    padding: 6px 10px;
    font-size: 0.78rem;
  }

  &__choices {
    padding-left: $space-sm;
    border-left: 3px solid $color-primary-light;
    display: flex;
    flex-direction: column;
    gap: $space-xs;
  }

  &__choice-row {
    display: grid;
    grid-template-columns: 1fr 1fr 90px 34px;
    gap: $space-xs;
    align-items: center;

    @include respond-max(sm) {
      grid-template-columns: 1fr 1fr;
    }
  }

  &__choice-del {
    width: 34px;
    height: 34px;
    border: 1px solid $color-border-strong;
    border-radius: $radius-sm;
    background-color: $color-surface;
    color: $color-danger;
    cursor: pointer;

    &:disabled {
      opacity: 0.4;
      cursor: not-allowed;
    }
  }

  &__add-choice {
    align-self: flex-start;
    border: none;
    background: transparent;
    color: $color-primary;
    font-size: 0.84rem;
    font-weight: 700;
    cursor: pointer;

    &:hover {
      text-decoration: underline;
    }
  }
}
</style>
