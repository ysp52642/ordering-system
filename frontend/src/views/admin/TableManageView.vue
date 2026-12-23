<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { adminApi } from '@/api/adminApi';
import { useAuthStore } from '@/stores/auth';
import type { DiningTable, DiningTablePayload, TableStatus } from '@/types/table';

const authStore = useAuthStore();
const canManageTable = computed(() => authStore.hasPermission('TABLE_MANAGE'));

const tables = ref<DiningTable[]>([]);
const loading = ref(true);
const errorMessage = ref('');
const copiedCode = ref('');

const modalOpen = ref(false);
const editingId = ref<number | null>(null);
const saving = ref(false);
const formError = ref('');

const form = ref<DiningTablePayload>({
  tableCode: '',
  tableName: '',
  capacity: 4,
  status: 'AVAILABLE',
});

const STATUS_META: Record<TableStatus, { label: string; className: string }> = {
  AVAILABLE: { label: '空桌可用', className: 'available' },
  OCCUPIED: { label: '用餐中', className: 'occupied' },
  INACTIVE: { label: '停用中', className: 'inactive' },
};

function getOrderUrl(tableCode: string): string {
  return `${window.location.origin}/menu?table=${encodeURIComponent(tableCode)}`;
}

async function loadTables() {
  loading.value = true;
  errorMessage.value = '';
  try {
    tables.value = await adminApi.listTables();
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '載入餐桌清單失敗';
  } finally {
    loading.value = false;
  }
}

function openCreateModal() {
  editingId.value = null;
  formError.value = '';
  form.value = {
    tableCode: `T0${tables.value.length + 1}`,
    tableName: '',
    capacity: 4,
    status: 'AVAILABLE',
  };
  modalOpen.value = true;
}

function openEditModal(table: DiningTable) {
  editingId.value = table.id;
  formError.value = '';
  form.value = {
    tableCode: table.tableCode,
    tableName: table.tableName,
    capacity: table.capacity,
    status: table.status,
  };
  modalOpen.value = true;
}

async function handleSave() {
  if (!form.value.tableCode.trim() || !form.value.tableName.trim()) {
    formError.value = '請填寫桌號代碼與餐桌名稱';
    return;
  }
  saving.value = true;
  formError.value = '';
  try {
    if (editingId.value === null) {
      const created = await adminApi.createTable(form.value);
      tables.value.push(created);
    } else {
      const updated = await adminApi.updateTable(editingId.value, form.value);
      tables.value = tables.value.map((t) => (t.id === updated.id ? updated : t));
    }
    modalOpen.value = false;
  } catch (err) {
    formError.value = err instanceof Error ? err.message : '儲存餐桌設定失敗';
  } finally {
    saving.value = false;
  }
}

async function handleDelete(table: DiningTable) {
  const confirmed = window.confirm(`確定要刪除餐桌「${table.tableCode} (${table.tableName})」嗎？`);
  if (!confirmed) return;
  errorMessage.value = '';
  try {
    await adminApi.deleteTable(table.id);
    tables.value = tables.value.filter((t) => t.id !== table.id);
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '刪除餐桌失敗';
  }
}

async function copyOrderLink(tableCode: string) {
  const url = getOrderUrl(tableCode);
  try {
    await navigator.clipboard.writeText(url);
    copiedCode.value = tableCode;
    window.setTimeout(() => {
      if (copiedCode.value === tableCode) {
        copiedCode.value = '';
      }
    }, 2000);
  } catch {
    window.prompt('請手動複製顧客點餐連結：', url);
  }
}

onMounted(loadTables);
</script>

<template>
  <div class="table-manage">
    <header class="table-manage__header">
      <div>
        <h1 class="table-manage__title">餐桌與點餐連結管理</h1>
        <p class="table-manage__subtitle">維護桌位容納人數、使用狀態與各桌專屬 QR 掃碼點餐網址</p>
      </div>
      <button v-if="canManageTable" type="button" class="table-manage__add-btn" @click="openCreateModal">
        + 新增餐桌
      </button>
    </header>

    <p v-if="errorMessage" class="table-manage__error">{{ errorMessage }}</p>

    <div v-if="loading" class="table-manage__loading">正在載入餐桌資料...</div>

    <section v-else class="table-manage__grid">
      <article v-for="table in tables" :key="table.id" class="table-card">
        <div class="table-card__top">
          <span class="table-card__code">{{ table.tableCode }}</span>
          <span
            class="table-card__status"
            :class="`table-card__status--${STATUS_META[table.status].className}`"
          >
            {{ STATUS_META[table.status].label }}
          </span>
        </div>

        <h2 class="table-card__name">{{ table.tableName }}</h2>
        <p class="table-card__meta">容納人數：{{ table.capacity }} 位 · Token：<code>{{ table.qrToken }}</code></p>

        <div class="table-card__qr-box">
          <span class="table-card__qr-label">顧客點餐網址</span>
          <code class="table-card__qr-url">{{ getOrderUrl(table.tableCode) }}</code>
          <div class="table-card__qr-actions">
            <button type="button" class="table-card__copy-btn" @click="copyOrderLink(table.tableCode)">
              {{ copiedCode === table.tableCode ? '已複製 ✓' : '複製點餐網址' }}
            </button>
            <a
              :href="`/menu?table=${encodeURIComponent(table.tableCode)}`"
              target="_blank"
              rel="noopener noreferrer"
              class="table-card__open-link"
            >
              開啟預覽 ↗
            </a>
          </div>
        </div>

        <footer v-if="canManageTable" class="table-card__footer">
          <button type="button" class="table-card__edit-btn" @click="openEditModal(table)">
            編輯設定
          </button>
          <button type="button" class="table-card__del-btn" @click="handleDelete(table)">
            刪除
          </button>
        </footer>
      </article>
    </section>

    <Teleport to="body">
      <div v-if="modalOpen" class="table-modal" @click.self="modalOpen = false">
        <div class="table-modal__dialog" role="dialog" aria-modal="true">
          <header class="table-modal__header">
            <h2 class="table-modal__title">{{ editingId === null ? '新增餐桌' : '編輯餐桌資料' }}</h2>
            <button type="button" class="table-modal__close" @click="modalOpen = false">✕</button>
          </header>

          <form class="table-modal__form" @submit.prevent="handleSave">
            <div class="table-modal__field">
              <label class="table-modal__label">桌號代碼 *</label>
              <input
                v-model="form.tableCode"
                type="text"
                required
                class="table-modal__input"
                placeholder="例如：T05"
              />
            </div>

            <div class="table-modal__field">
              <label class="table-modal__label">餐桌顯示名稱 *</label>
              <input
                v-model="form.tableName"
                type="text"
                required
                class="table-modal__input"
                placeholder="例如：B2 庭園景觀四人桌"
              />
            </div>

            <div class="table-modal__row">
              <div class="table-modal__field">
                <label class="table-modal__label">容納人數 *</label>
                <input
                  v-model.number="form.capacity"
                  type="number"
                  min="1"
                  max="30"
                  required
                  class="table-modal__input"
                />
              </div>

              <div class="table-modal__field">
                <label class="table-modal__label">餐桌狀態</label>
                <select v-model="form.status" class="table-modal__input">
                  <option value="AVAILABLE">空桌可用 (AVAILABLE)</option>
                  <option value="OCCUPIED">用餐中 (OCCUPIED)</option>
                  <option value="INACTIVE">停用中 (INACTIVE)</option>
                </select>
              </div>
            </div>

            <p v-if="formError" class="table-manage__error">{{ formError }}</p>

            <footer class="table-modal__footer">
              <button type="button" class="table-modal__cancel" @click="modalOpen = false">
                取消
              </button>
              <button type="submit" class="table-modal__save" :disabled="saving">
                {{ saving ? '儲存中...' : '確認儲存' }}
              </button>
            </footer>
          </form>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<style lang="scss" scoped>
.table-manage {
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

  &__grid {
    display: grid;
    grid-template-columns: 1fr;
    gap: $space-lg;

    @include respond-to(md) {
      grid-template-columns: repeat(2, 1fr);
    }

    @include respond-to(xl) {
      grid-template-columns: repeat(3, 1fr);
    }
  }
}

.table-card {
  @include card-surface;
  padding: $space-lg;
  display: flex;
  flex-direction: column;
  gap: $space-sm;

  &__top {
    @include flex-between;
  }

  &__code {
    padding: 4px 12px;
    border-radius: $radius-sm;
    background-color: $color-ink;
    color: #ffffff;
    font-family: $font-mono;
    font-weight: 700;
    font-size: 0.92rem;
  }

  &__status {
    padding: 3px 10px;
    border-radius: $radius-pill;
    font-size: 0.78rem;
    font-weight: 700;

    &--available {
      background-color: $color-ready-bg;
      color: $color-ready;
    }

    &--occupied {
      background-color: $color-pending-bg;
      color: $color-pending;
    }

    &--inactive {
      background-color: $color-completed-bg;
      color: $color-completed;
    }
  }

  &__name {
    font-size: 1.12rem;
    font-weight: 700;
  }

  &__meta {
    font-size: 0.82rem;
    color: $color-ink-secondary;

    code {
      font-family: $font-mono;
    }
  }

  &__qr-box {
    margin-top: $space-xs;
    padding: $space-sm;
    border-radius: $radius-sm;
    background-color: $color-bg;
    border: 1px dashed $color-border-strong;
    display: flex;
    flex-direction: column;
    gap: $space-xs;
  }

  &__qr-label {
    font-size: 0.75rem;
    font-weight: 700;
    color: $color-ink-muted;
  }

  &__qr-url {
    font-family: $font-mono;
    font-size: 0.78rem;
    word-break: break-all;
    color: $color-ink;
  }

  &__qr-actions {
    display: flex;
    gap: $space-xs;
    flex-wrap: wrap;
  }

  &__copy-btn {
    @include button-secondary;
    padding: 5px 10px;
    font-size: 0.78rem;
  }

  &__open-link {
    @include button-secondary;
    padding: 5px 10px;
    font-size: 0.78rem;
    color: $color-primary-dark;
  }

  &__footer {
    margin-top: auto;
    padding-top: $space-sm;
    border-top: 1px solid $color-border;
    display: flex;
    gap: $space-xs;
  }

  &__edit-btn {
    @include button-secondary;
    flex: 1;
    padding: 7px 12px;
    font-size: 0.84rem;
  }

  &__del-btn {
    @include button-danger;
    padding: 7px 12px;
    font-size: 0.84rem;
  }
}

.table-modal {
  position: fixed;
  inset: 0;
  z-index: $z-modal;
  background-color: rgba(31, 26, 23, 0.54);
  @include flex-center;
  padding: $space-md;

  &__dialog {
    width: 100%;
    max-width: 480px;
    background-color: $color-surface;
    border-radius: $radius-lg;
    box-shadow: $shadow-lg;
    overflow: hidden;
  }

  &__header {
    @include flex-between;
    padding: $space-md $space-lg;
    border-bottom: 1px solid $color-border;
    background-color: $color-bg;
  }

  &__title {
    font-size: 1.1rem;
    font-weight: 700;
  }

  &__close {
    border: none;
    background: transparent;
    font-size: 1.1rem;
    cursor: pointer;
  }

  &__form {
    padding: $space-lg;
    display: flex;
    flex-direction: column;
    gap: $space-md;
  }

  &__row {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: $space-md;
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
  }

  &__footer {
    display: flex;
    justify-content: flex-end;
    gap: $space-sm;
    padding-top: $space-sm;
  }

  &__cancel {
    @include button-secondary;
  }

  &__save {
    @include button-primary;
  }
}
</style>
