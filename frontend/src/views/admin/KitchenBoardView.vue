<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue';
import { adminApi } from '@/api/adminApi';
import { useAuthStore } from '@/stores/auth';
import type { Order, OrderStatus } from '@/types/order';

const authStore = useAuthStore();
const canManageKitchen = computed(() => authStore.hasPermission('KITCHEN_MANAGE'));

const orders = ref<Order[]>([]);
const loading = ref(true);
const errorMessage = ref('');
const updatingOrderId = ref<number | null>(null);
const lastSyncTime = ref('');
const autoPolling = ref(true);
const showHistory = ref(false);

let pollTimer: number | null = null;

interface KanbanColumn {
  status: OrderStatus;
  title: string;
  subtitle: string;
  nextStatus: OrderStatus;
  nextActionLabel: string;
}

const COLUMNS: KanbanColumn[] = [
  {
    status: 'PENDING',
    title: '待處理',
    subtitle: '新進顧客訂單',
    nextStatus: 'PREPARING',
    nextActionLabel: '開始製作 →',
  },
  {
    status: 'PREPARING',
    title: '製作中',
    subtitle: '廚房烹調準備中',
    nextStatus: 'READY',
    nextActionLabel: '標記可出餐 →',
  },
  {
    status: 'READY',
    title: '可出餐',
    subtitle: '待外場送達餐桌',
    nextStatus: 'COMPLETED',
    nextActionLabel: '完成送餐 ✓',
  },
];

const ordersByStatus = computed(() => ({
  PENDING: orders.value.filter((o) => o.status === 'PENDING'),
  PREPARING: orders.value.filter((o) => o.status === 'PREPARING'),
  READY: orders.value.filter((o) => o.status === 'READY'),
}));

const historyOrders = computed(() =>
  orders.value.filter((o) => o.status === 'COMPLETED' || o.status === 'CANCELLED').slice(0, 12)
);

function formatClock(iso: string): string {
  return new Date(iso).toLocaleTimeString('zh-TW', {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  });
}

async function fetchOrders(silent = false) {
  if (!silent) {
    loading.value = true;
  }
  errorMessage.value = '';
  try {
    orders.value = await adminApi.listOrders();
    lastSyncTime.value = formatClock(new Date().toISOString());
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '無法取得訂單資料';
  } finally {
    loading.value = false;
  }
}

async function advanceOrder(orderId: number, targetStatus: OrderStatus) {
  updatingOrderId.value = orderId;
  errorMessage.value = '';
  try {
    const updated = await adminApi.updateOrderStatus(orderId, targetStatus);
    orders.value = orders.value.map((o) => (o.id === updated.id ? updated : o));
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '更新訂單狀態失敗';
  } finally {
    updatingOrderId.value = null;
  }
}

async function cancelOrder(order: Order) {
  const confirmed = window.confirm(`確定要取消訂單 ${order.orderNo}（桌號 ${order.tableCode}）嗎？`);
  if (!confirmed) return;
  await advanceOrder(order.id, 'CANCELLED');
}

function toggleAutoPolling() {
  autoPolling.value = !autoPolling.value;
  if (autoPolling.value) {
    startPolling();
  } else {
    stopPolling();
  }
}

function startPolling() {
  stopPolling();
  pollTimer = window.setInterval(() => {
    fetchOrders(true);
  }, 5000);
}

function stopPolling() {
  if (pollTimer !== null) {
    window.clearInterval(pollTimer);
    pollTimer = null;
  }
}

onMounted(async () => {
  await fetchOrders(false);
  startPolling();
});

onUnmounted(() => {
  stopPolling();
});
</script>

<template>
  <div class="kitchen-page">
    <header class="kitchen-page__header">
      <div>
        <h1 class="kitchen-page__title">廚房出餐看板</h1>
        <p class="kitchen-page__subtitle">
          即時掌握各桌進單與備餐節奏
          <template v-if="lastSyncTime"> · 最後同步：{{ lastSyncTime }}</template>
        </p>
      </div>

      <div class="kitchen-page__toolbar">
        <button
          type="button"
          class="kitchen-page__poll-btn"
          :class="{ 'kitchen-page__poll-btn--active': autoPolling }"
          @click="toggleAutoPolling"
        >
          {{ autoPolling ? '● 每 5 秒輪詢中' : '○ 已暫停輪詢' }}
        </button>
        <button type="button" class="kitchen-page__secondary-btn" @click="fetchOrders(false)">
          立即刷新
        </button>
        <button type="button" class="kitchen-page__secondary-btn" @click="showHistory = !showHistory">
          {{ showHistory ? '隱藏已結案訂單' : `檢視近期結案 (${historyOrders.length})` }}
        </button>
      </div>
    </header>

    <p v-if="errorMessage" class="kitchen-page__error">{{ errorMessage }}</p>

    <div v-if="loading && orders.length === 0" class="kitchen-page__loading">
      正在載入廚房訂單看板...
    </div>

    <section v-else class="kanban-board">
      <div
        v-for="col in COLUMNS"
        :key="col.status"
        class="kanban-col"
        :class="`kanban-col--${col.status.toLowerCase()}`"
      >
        <header class="kanban-col__header">
          <div>
            <h2 class="kanban-col__title">{{ col.title }}</h2>
            <p class="kanban-col__sub">{{ col.subtitle }}</p>
          </div>
          <span class="kanban-col__count">
            {{ ordersByStatus[col.status as 'PENDING' | 'PREPARING' | 'READY'].length }}
          </span>
        </header>

        <div class="kanban-col__list">
          <div
            v-if="ordersByStatus[col.status as 'PENDING' | 'PREPARING' | 'READY'].length === 0"
            class="kanban-col__empty"
          >
            目前無{{ col.title }}訂單
          </div>

          <article
            v-for="order in ordersByStatus[col.status as 'PENDING' | 'PREPARING' | 'READY']"
            :key="order.id"
            class="ticket-card"
          >
            <div class="ticket-card__top">
              <span class="ticket-card__table">{{ order.tableCode }}</span>
              <span class="ticket-card__time">{{ formatClock(order.createdAt) }}</span>
            </div>
            <p class="ticket-card__no">{{ order.orderNo }}</p>

            <ul class="ticket-card__items">
              <li v-for="item in order.items" :key="item.id" class="ticket-card__item">
                <div class="ticket-card__item-head">
                  <strong>{{ item.itemName }}</strong>
                  <span class="ticket-card__qty">× {{ item.quantity }}</span>
                </div>
                <div v-if="item.selectedOptions.length > 0" class="ticket-card__opts">
                  <span
                    v-for="opt in item.selectedOptions"
                    :key="`${opt.groupId}-${opt.choiceId}`"
                    class="ticket-card__opt"
                  >
                    {{ opt.choiceName }}
                  </span>
                </div>
                <p v-if="item.itemNote" class="ticket-card__item-note">註：{{ item.itemNote }}</p>
              </li>
            </ul>

            <p v-if="order.note" class="ticket-card__order-note">整單備註：{{ order.note }}</p>

            <div class="ticket-card__footer">
              <span class="ticket-card__amount">NT$ {{ Number(order.totalAmount).toFixed(0) }}</span>
              <div v-if="canManageKitchen" class="ticket-card__actions">
                <button
                  v-if="order.status === 'PENDING'"
                  type="button"
                  class="ticket-card__cancel-btn"
                  :disabled="updatingOrderId === order.id"
                  @click="cancelOrder(order)"
                >
                  取消
                </button>
                <button
                  type="button"
                  class="ticket-card__advance-btn"
                  :disabled="updatingOrderId === order.id"
                  @click="advanceOrder(order.id, col.nextStatus)"
                >
                  {{ updatingOrderId === order.id ? '處理中...' : col.nextActionLabel }}
                </button>
              </div>
            </div>
          </article>
        </div>
      </div>
    </section>

    <section v-if="showHistory" class="history-panel">
      <h2 class="history-panel__title">近期已完成 / 已取消訂單</h2>
      <p v-if="historyOrders.length === 0" class="history-panel__empty">尚無歷史結案訂單</p>
      <div v-else class="history-panel__grid">
        <div v-for="order in historyOrders" :key="order.id" class="history-panel__item">
          <div class="history-panel__row">
            <strong>{{ order.tableCode }} · {{ order.orderNo }}</strong>
            <span
              class="history-panel__badge"
              :class="`history-panel__badge--${order.status.toLowerCase()}`"
            >
              {{ order.status === 'COMPLETED' ? '已完成' : '已取消' }}
            </span>
          </div>
          <p class="history-panel__meta">
            {{ order.items.length }} 道品項 · NT$ {{ Number(order.totalAmount).toFixed(0) }} ·
            {{ formatClock(order.updatedAt) }}
          </p>
        </div>
      </div>
    </section>
  </div>
</template>

<style lang="scss" scoped>
.kitchen-page {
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

  &__toolbar {
    display: flex;
    flex-wrap: wrap;
    gap: $space-xs;
  }

  &__poll-btn {
    @include button-secondary;
    font-size: 0.84rem;
    padding: 8px 14px;

    &--active {
      background-color: $color-accent-light;
      border-color: rgba($color-accent, 0.35);
      color: $color-accent;
    }
  }

  &__secondary-btn {
    @include button-secondary;
    font-size: 0.84rem;
    padding: 8px 14px;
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
}

.kanban-board {
  display: grid;
  grid-template-columns: 1fr;
  gap: $space-lg;
  align-items: start;

  @include respond-to(lg) {
    grid-template-columns: repeat(3, 1fr);
  }
}

.kanban-col {
  @include card-surface;
  background-color: $color-surface-muted;
  overflow: hidden;

  &__header {
    @include flex-between;
    padding: $space-md;
    background-color: $color-surface;
    border-bottom: 3px solid $color-border;

    .kanban-col--pending & {
      border-bottom-color: $color-pending;
    }
    .kanban-col--preparing & {
      border-bottom-color: $color-preparing;
    }
    .kanban-col--ready & {
      border-bottom-color: $color-ready;
    }
  }

  &__title {
    font-size: 1.08rem;
    font-weight: 700;
  }

  &__sub {
    font-size: 0.78rem;
    color: $color-ink-muted;
  }

  &__count {
    @include flex-center;
    min-width: 30px;
    height: 30px;
    padding: 0 8px;
    border-radius: $radius-pill;
    font-weight: 700;
    font-size: 0.88rem;

    .kanban-col--pending & {
      background-color: $color-pending-bg;
      color: $color-pending;
    }
    .kanban-col--preparing & {
      background-color: $color-preparing-bg;
      color: $color-preparing;
    }
    .kanban-col--ready & {
      background-color: $color-ready-bg;
      color: $color-ready;
    }
  }

  &__list {
    padding: $space-md;
    display: flex;
    flex-direction: column;
    gap: $space-md;
    min-height: 220px;
  }

  &__empty {
    margin: auto 0;
    text-align: center;
    padding: $space-xl $space-sm;
    color: $color-ink-muted;
    font-size: 0.88rem;
  }
}

.ticket-card {
  @include card-surface;
  padding: $space-md;
  display: flex;
  flex-direction: column;
  gap: $space-sm;

  &__top {
    @include flex-between;
  }

  &__table {
    padding: 3px 10px;
    border-radius: $radius-pill;
    background-color: $color-ink;
    color: #ffffff;
    font-weight: 700;
    font-size: 0.85rem;
  }

  &__time {
    font-size: 0.8rem;
    color: $color-ink-muted;
  }

  &__no {
    font-family: $font-mono;
    font-size: 0.78rem;
    color: $color-ink-secondary;
  }

  &__items {
    list-style: none;
    margin: 0;
    padding: $space-xs 0;
    border-top: 1px dashed $color-border;
    border-bottom: 1px dashed $color-border;
    display: flex;
    flex-direction: column;
    gap: $space-xs;
  }

  &__item-head {
    @include flex-between;
    font-size: 0.92rem;
  }

  &__qty {
    font-weight: 700;
    color: $color-primary;
  }

  &__opts {
    display: flex;
    flex-wrap: wrap;
    gap: 4px;
    margin-top: 4px;
  }

  &__opt {
    font-size: 0.74rem;
    padding: 1px 7px;
    border-radius: $radius-sm;
    background-color: $color-primary-light;
    color: $color-primary-dark;
  }

  &__item-note {
    margin-top: 3px;
    font-size: 0.78rem;
    color: $color-ink-secondary;
  }

  &__order-note {
    padding: 6px 10px;
    border-radius: $radius-sm;
    background-color: $color-pending-bg;
    color: $color-ink;
    font-size: 0.82rem;
  }

  &__footer {
    @include flex-between;
    gap: $space-xs;
    flex-wrap: wrap;
  }

  &__amount {
    font-weight: 700;
    color: $color-ink;
  }

  &__actions {
    display: flex;
    gap: $space-xs;
  }

  &__cancel-btn {
    @include button-danger;
    padding: 6px 10px;
    font-size: 0.8rem;
  }

  &__advance-btn {
    @include button-primary;
    padding: 7px 12px;
    font-size: 0.82rem;
  }
}

.history-panel {
  @include card-surface;
  padding: $space-lg;

  &__title {
    font-size: 1.05rem;
    margin-bottom: $space-md;
  }

  &__empty {
    color: $color-ink-muted;
    font-size: 0.9rem;
  }

  &__grid {
    display: grid;
    grid-template-columns: 1fr;
    gap: $space-sm;

    @include respond-to(md) {
      grid-template-columns: repeat(2, 1fr);
    }

    @include respond-to(xl) {
      grid-template-columns: repeat(3, 1fr);
    }
  }

  &__item {
    padding: $space-sm $space-md;
    border: 1px solid $color-border;
    border-radius: $radius-sm;
    background-color: $color-bg;
  }

  &__row {
    @include flex-between;
    gap: $space-xs;
    font-size: 0.88rem;
  }

  &__badge {
    padding: 2px 8px;
    border-radius: $radius-pill;
    font-size: 0.74rem;
    font-weight: 600;

    &--completed {
      background-color: $color-completed-bg;
      color: $color-completed;
    }

    &--cancelled {
      background-color: $color-danger-bg;
      color: $color-danger;
    }
  }

  &__meta {
    margin-top: 4px;
    font-size: 0.8rem;
    color: $color-ink-muted;
  }
}
</style>
