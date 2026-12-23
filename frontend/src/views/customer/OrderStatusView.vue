<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue';
import { useRoute, RouterLink } from 'vue-router';
import { publicApi } from '@/api/publicApi';
import type { Order, OrderStatus } from '@/types/order';

const route = useRoute();
const orderNo = computed(() => String(route.params.orderNo || ''));

const order = ref<Order | null>(null);
const loading = ref(true);
const errorMessage = ref('');
const lastUpdatedText = ref('');
const pollingActive = ref(true);

let pollTimer: number | null = null;

interface StepMeta {
  status: OrderStatus;
  label: string;
  desc: string;
}

const STEPS: StepMeta[] = [
  { status: 'PENDING', label: '訂單已送出', desc: '等待廚房接單確認' },
  { status: 'PREPARING', label: '餐點製作中', desc: '主廚正在為您現做料理' },
  { status: 'READY', label: '餐點已完成', desc: '即將由服務人員為您上桌' },
  { status: 'COMPLETED', label: '已送達結案', desc: '祝您用餐愉快' },
];

const STATUS_LABELS: Record<OrderStatus, string> = {
  PENDING: '待廚房接單',
  PREPARING: '餐點製作中',
  READY: '已出餐／待上桌',
  COMPLETED: '已完成送餐',
  CANCELLED: '訂單已取消',
};

const activeStepIndex = computed(() => {
  if (!order.value) return 0;
  const idx = STEPS.findIndex((s) => s.status === order.value?.status);
  return idx >= 0 ? idx : 0;
});

const isTerminal = computed(
  () => order.value?.status === 'COMPLETED' || order.value?.status === 'CANCELLED'
);

function formatTime(iso: string): string {
  const date = new Date(iso);
  return date.toLocaleTimeString('zh-TW', {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  });
}

async function fetchOrder(silent = false) {
  if (!orderNo.value) return;
  if (!silent) {
    loading.value = true;
  }
  errorMessage.value = '';
  try {
    order.value = await publicApi.getOrderStatus(orderNo.value);
    lastUpdatedText.value = formatTime(new Date().toISOString());
    if (isTerminal.value) {
      stopPolling();
    }
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '查詢訂單進度失敗';
  } finally {
    loading.value = false;
  }
}

function startPolling() {
  stopPolling();
  pollingActive.value = true;
  pollTimer = window.setInterval(() => {
    fetchOrder(true);
  }, 5000);
}

function stopPolling() {
  pollingActive.value = false;
  if (pollTimer !== null) {
    window.clearInterval(pollTimer);
    pollTimer = null;
  }
}

onMounted(async () => {
  await fetchOrder(false);
  if (!isTerminal.value) {
    startPolling();
  }
});

onUnmounted(() => {
  stopPolling();
});
</script>

<template>
  <div class="status-page">
    <div class="status-page__container">
      <header class="status-page__top">
        <RouterLink
          :to="order ? `/menu?table=${order.tableCode}` : '/menu'"
          class="status-page__back"
        >
          ← 返回菜單加點
        </RouterLink>
        <div class="status-page__poll-pill" :class="{ 'status-page__poll-pill--live': pollingActive }">
          <span class="status-page__poll-dot" />
          <span>{{ pollingActive ? '每 5 秒自動更新中' : '已結束即時追蹤' }}</span>
        </div>
      </header>

      <div v-if="loading" class="status-page__card status-page__center">
        <p>正在讀取訂單進度...</p>
      </div>

      <div v-else-if="errorMessage" class="status-page__card status-page__center">
        <p class="status-page__error">{{ errorMessage }}</p>
        <button type="button" class="status-page__btn" @click="fetchOrder(false)">重新查詢</button>
      </div>

      <template v-else-if="order">
        <section class="status-page__card status-page__hero">
          <div class="status-page__hero-meta">
            <span class="status-page__table-chip">桌號 {{ order.tableCode }}</span>
            <span class="status-page__order-no">{{ order.orderNo }}</span>
          </div>

          <h1 class="status-page__headline" :class="`status-page__headline--${order.status.toLowerCase()}`">
            {{ STATUS_LABELS[order.status] }}
          </h1>

          <p class="status-page__timestamp">
            下單時間：{{ formatTime(order.createdAt) }}
            <template v-if="lastUpdatedText"> · 最後更新：{{ lastUpdatedText }}</template>
          </p>

          <div v-if="order.status === 'CANCELLED'" class="status-page__cancelled-box">
            此訂單已取消，如有疑問請洽現場服務人員。
          </div>

          <ol v-else class="status-stepper">
            <li
              v-for="(step, idx) in STEPS"
              :key="step.status"
              class="status-stepper__item"
              :class="{
                'status-stepper__item--done': idx < activeStepIndex,
                'status-stepper__item--current': idx === activeStepIndex,
              }"
            >
              <div class="status-stepper__circle">{{ idx < activeStepIndex ? '✓' : idx + 1 }}</div>
              <div class="status-stepper__text">
                <strong class="status-stepper__label">{{ step.label }}</strong>
                <span class="status-stepper__desc">{{ step.desc }}</span>
              </div>
            </li>
          </ol>

          <div class="status-page__actions">
            <button type="button" class="status-page__refresh-btn" @click="fetchOrder(true)">
              立即刷新狀態
            </button>
            <RouterLink :to="`/menu?table=${order.tableCode}`" class="status-page__btn">
              繼續加點其他餐點
            </RouterLink>
          </div>
        </section>

        <section class="status-page__card">
          <h2 class="status-page__section-title">訂單明細</h2>

          <ul class="order-items">
            <li v-for="item in order.items" :key="item.id" class="order-items__row">
              <div class="order-items__info">
                <div class="order-items__name-line">
                  <strong class="order-items__name">{{ item.itemName }}</strong>
                  <span class="order-items__qty">× {{ item.quantity }}</span>
                </div>

                <div v-if="item.selectedOptions.length > 0" class="order-items__options">
                  <span
                    v-for="opt in item.selectedOptions"
                    :key="`${opt.groupId}-${opt.choiceId}`"
                    class="order-items__opt-tag"
                  >
                    {{ opt.groupName }}：{{ opt.choiceName }}
                    <template v-if="Number(opt.priceDelta) > 0">(+{{ Number(opt.priceDelta).toFixed(0) }})</template>
                  </span>
                </div>

                <p v-if="item.itemNote" class="order-items__note">備註：{{ item.itemNote }}</p>
              </div>
              <span class="order-items__subtotal">NT$ {{ Number(item.subtotal).toFixed(0) }}</span>
            </li>
          </ul>

          <p v-if="order.note" class="status-page__order-note">整單備註：{{ order.note }}</p>

          <div class="status-page__total-bar">
            <span>實付總計（後端核定）</span>
            <strong class="status-page__total-amount">NT$ {{ Number(order.totalAmount).toFixed(0) }}</strong>
          </div>
        </section>
      </template>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.status-page {
  min-height: 100vh;
  padding: $space-lg $space-md $space-2xl;

  &__container {
    max-width: 760px;
    margin: 0 auto;
    display: flex;
    flex-direction: column;
    gap: $space-lg;
  }

  &__top {
    @include flex-between;
    flex-wrap: wrap;
    gap: $space-sm;
  }

  &__back {
    font-weight: 600;
    color: $color-ink-secondary;

    &:hover {
      color: $color-primary;
    }
  }

  &__poll-pill {
    display: inline-flex;
    align-items: center;
    gap: $space-xs;
    padding: 5px 12px;
    border-radius: $radius-pill;
    background-color: $color-surface-muted;
    color: $color-ink-secondary;
    font-size: 0.8rem;
    font-weight: 600;

    &--live {
      background-color: $color-accent-light;
      color: $color-accent;
    }
  }

  &__poll-dot {
    width: 8px;
    height: 8px;
    border-radius: $radius-pill;
    background-color: currentColor;
  }

  &__card {
    @include card-surface;
    padding: $space-lg;
  }

  &__center {
    text-align: center;
    padding: $space-2xl $space-lg;
  }

  &__error {
    color: $color-danger;
    font-weight: 600;
    margin-bottom: $space-md;
  }

  &__hero {
    display: flex;
    flex-direction: column;
    gap: $space-md;
  }

  &__hero-meta {
    display: flex;
    align-items: center;
    gap: $space-sm;
    flex-wrap: wrap;
  }

  &__table-chip {
    padding: 4px 12px;
    border-radius: $radius-pill;
    background-color: $color-primary-light;
    color: $color-primary-dark;
    font-size: 0.84rem;
    font-weight: 700;
  }

  &__order-no {
    font-family: $font-mono;
    font-size: 0.86rem;
    color: $color-ink-secondary;
  }

  &__headline {
    font-size: 1.75rem;
    font-weight: 700;

    &--pending {
      color: $color-pending;
    }
    &--preparing {
      color: $color-preparing;
    }
    &--ready {
      color: $color-ready;
    }
    &--completed {
      color: $color-completed;
    }
    &--cancelled {
      color: $color-danger;
    }
  }

  &__timestamp {
    font-size: 0.86rem;
    color: $color-ink-muted;
  }

  &__cancelled-box {
    padding: $space-md;
    border-radius: $radius-sm;
    background-color: $color-danger-bg;
    color: $color-danger;
    font-weight: 600;
  }

  &__actions {
    display: flex;
    flex-wrap: wrap;
    gap: $space-sm;
    padding-top: $space-xs;
  }

  &__refresh-btn {
    @include button-secondary;
  }

  &__btn {
    @include button-primary;
  }

  &__section-title {
    font-size: 1.1rem;
    font-weight: 700;
    margin-bottom: $space-md;
  }

  &__order-note {
    margin-top: $space-md;
    padding: $space-sm $space-md;
    border-radius: $radius-sm;
    background-color: $color-bg;
    font-size: 0.88rem;
    color: $color-ink-secondary;
  }

  &__total-bar {
    margin-top: $space-md;
    padding-top: $space-md;
    border-top: 2px solid $color-border;
    @include flex-between;
    font-weight: 600;
  }

  &__total-amount {
    font-size: 1.4rem;
    color: $color-primary;
  }
}

.status-stepper {
  list-style: none;
  margin: $space-xs 0;
  padding: 0;
  display: grid;
  grid-template-columns: 1fr;
  gap: $space-sm;

  @include respond-to(sm) {
    grid-template-columns: repeat(4, 1fr);
    gap: $space-sm;
  }

  &__item {
    display: flex;
    align-items: center;
    gap: $space-sm;
    padding: $space-sm;
    border: 1px solid $color-border;
    border-radius: $radius-md;
    background-color: $color-bg;
    opacity: 0.65;

    @include respond-to(sm) {
      flex-direction: column;
      text-align: center;
    }

    &--done {
      opacity: 1;
      border-color: $color-accent;
      background-color: $color-accent-light;
    }

    &--current {
      opacity: 1;
      border-color: $color-primary;
      background-color: $color-primary-light;
      box-shadow: $shadow-xs;
    }
  }

  &__circle {
    @include flex-center;
    width: 32px;
    height: 32px;
    flex-shrink: 0;
    border-radius: $radius-pill;
    background-color: $color-surface;
    border: 2px solid $color-border-strong;
    font-weight: 700;
    font-size: 0.88rem;

    .status-stepper__item--done & {
      background-color: $color-accent;
      border-color: $color-accent;
      color: #ffffff;
    }

    .status-stepper__item--current & {
      background-color: $color-primary;
      border-color: $color-primary;
      color: #ffffff;
    }
  }

  &__text {
    display: flex;
    flex-direction: column;
    gap: 2px;
  }

  &__label {
    font-size: 0.9rem;
    color: $color-ink;
  }

  &__desc {
    font-size: 0.76rem;
    color: $color-ink-secondary;
  }
}

.order-items {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: $space-sm;

  &__row {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    gap: $space-md;
    padding-bottom: $space-sm;
    border-bottom: 1px dashed $color-border;

    &:last-child {
      border-bottom: none;
      padding-bottom: 0;
    }
  }

  &__name-line {
    display: flex;
    align-items: baseline;
    gap: $space-xs;
  }

  &__name {
    font-size: 0.98rem;
  }

  &__qty {
    font-size: 0.86rem;
    color: $color-ink-secondary;
  }

  &__options {
    margin-top: 6px;
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  &__opt-tag {
    font-size: 0.76rem;
    padding: 2px 8px;
    border-radius: $radius-pill;
    background-color: $color-surface-muted;
    color: $color-ink-secondary;
  }

  &__note {
    margin-top: 4px;
    font-size: 0.8rem;
    color: $color-ink-muted;
  }

  &__subtotal {
    font-weight: 700;
    color: $color-ink;
    white-space: nowrap;
  }
}
</style>
