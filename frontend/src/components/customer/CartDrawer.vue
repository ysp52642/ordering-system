<script setup lang="ts">
import { ref } from 'vue';
import { useRouter } from 'vue-router';
import { publicApi } from '@/api/publicApi';
import { useCartStore } from '@/stores/cart';

interface Props {
  visible: boolean;
}

defineProps<Props>();

const emit = defineEmits<{
  (e: 'close'): void;
}>();

const router = useRouter();
const cartStore = useCartStore();

const orderNote = ref('');
const submitting = ref(false);
const errorMessage = ref('');

async function handleSubmitOrder() {
  if (cartStore.isEmpty) return;
  if (!cartStore.tableCode) {
    errorMessage.value = '請先選擇桌號再送出訂單';
    return;
  }

  submitting.value = true;
  errorMessage.value = '';
  try {
    const payload = cartStore.toOrderPayload(orderNote.value);
    const createdOrder = await publicApi.createOrder(payload);
    cartStore.clearCart();
    orderNote.value = '';
    emit('close');
    await router.push({
      name: 'order-status',
      params: { orderNo: createdOrder.orderNo },
    });
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '送出訂單失敗，請稍後再試';
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <Teleport to="body">
    <Transition name="drawer-fade">
      <div v-if="visible" class="cart-drawer" @click.self="emit('close')">
        <aside class="cart-drawer__panel" role="dialog" aria-modal="true" aria-label="購物車明細">
          <header class="cart-drawer__header">
            <div>
              <h2 class="cart-drawer__title">購物車明細</h2>
              <p class="cart-drawer__table">
                桌號：<strong>{{ cartStore.tableCode || '未選擇' }}</strong> · 共 {{ cartStore.totalCount }} 項
              </p>
            </div>
            <button type="button" class="cart-drawer__close" aria-label="關閉購物車" @click="emit('close')">
              ✕
            </button>
          </header>

          <div class="cart-drawer__body">
            <div v-if="cartStore.isEmpty" class="cart-drawer__empty">
              <p class="cart-drawer__empty-title">目前購物車是空的</p>
              <p class="cart-drawer__empty-desc">點擊菜單上的餐點即可客製化規格並加入購物車。</p>
            </div>

            <ul v-else class="cart-drawer__list">
              <li v-for="item in cartStore.items" :key="item.cartKey" class="cart-drawer__item">
                <div class="cart-drawer__item-top">
                  <div class="cart-drawer__item-info">
                    <h3 class="cart-drawer__item-name">{{ item.itemName }}</h3>
                    <div v-if="item.selectedOptions.length > 0" class="cart-drawer__tags">
                      <span
                        v-for="opt in item.selectedOptions"
                        :key="`${opt.groupId}-${opt.choiceId}`"
                        class="cart-drawer__tag"
                      >
                        {{ opt.choiceName }}
                        <template v-if="opt.priceDelta > 0">(+{{ opt.priceDelta }})</template>
                      </span>
                    </div>
                    <p v-if="item.itemNote" class="cart-drawer__item-note">備註：{{ item.itemNote }}</p>
                  </div>
                  <button
                    type="button"
                    class="cart-drawer__remove"
                    aria-label="移除品項"
                    @click="cartStore.removeItem(item.cartKey)"
                  >
                    移除
                  </button>
                </div>

                <div class="cart-drawer__item-bottom">
                  <span class="cart-drawer__price">
                    NT$ {{ (item.unitPrice * item.quantity).toFixed(0) }}
                    <small class="cart-drawer__unit">（單價 NT$ {{ item.unitPrice.toFixed(0) }}）</small>
                  </span>
                  <div class="cart-drawer__qty-controls">
                    <button
                      type="button"
                      class="cart-drawer__qty-btn"
                      @click="cartStore.updateQuantity(item.cartKey, -1)"
                    >
                      −
                    </button>
                    <span class="cart-drawer__qty-val">{{ item.quantity }}</span>
                    <button
                      type="button"
                      class="cart-drawer__qty-btn"
                      @click="cartStore.updateQuantity(item.cartKey, 1)"
                    >
                      +
                    </button>
                  </div>
                </div>
              </li>
            </ul>

            <div v-if="!cartStore.isEmpty" class="cart-drawer__order-note">
              <label for="order-note-textarea" class="cart-drawer__note-label">整筆訂單備註（選填）</label>
              <textarea
                id="order-note-textarea"
                v-model="orderNote"
                rows="2"
                maxlength="300"
                class="cart-drawer__textarea"
                placeholder="例如：飲品餐後上、需要兒童餐具"
              />
            </div>

            <p v-if="errorMessage" class="cart-drawer__error">{{ errorMessage }}</p>
          </div>

          <footer v-if="!cartStore.isEmpty" class="cart-drawer__footer">
            <div class="cart-drawer__summary">
              <span class="cart-drawer__summary-label">預估總金額（送出時由後端覆核）</span>
              <strong class="cart-drawer__summary-amount">NT$ {{ cartStore.totalAmount.toFixed(0) }}</strong>
            </div>

            <div class="cart-drawer__actions">
              <button
                type="button"
                class="cart-drawer__clear-btn"
                :disabled="submitting"
                @click="cartStore.clearCart()"
              >
                清空
              </button>
              <button
                type="button"
                class="cart-drawer__submit-btn"
                :disabled="submitting || !cartStore.tableCode"
                @click="handleSubmitOrder"
              >
                {{ submitting ? '送單中...' : '確認送出訂單' }}
              </button>
            </div>
          </footer>
        </aside>
      </div>
    </Transition>
  </Teleport>
</template>

<style lang="scss" scoped>
.cart-drawer {
  position: fixed;
  inset: 0;
  z-index: $z-drawer;
  background-color: rgba(31, 26, 23, 0.5);
  backdrop-filter: blur(2px);
  display: flex;
  justify-content: flex-end;

  &__panel {
    width: 100%;
    max-width: 440px;
    height: 100%;
    background-color: $color-surface;
    box-shadow: $shadow-lg;
    display: flex;
    flex-direction: column;
  }

  &__header {
    @include flex-between;
    padding: $space-md $space-lg;
    border-bottom: 1px solid $color-border;
    background-color: $color-bg;
  }

  &__title {
    font-size: 1.2rem;
    font-weight: 700;
  }

  &__table {
    font-size: 0.86rem;
    color: $color-ink-secondary;
  }

  &__close {
    width: 34px;
    height: 34px;
    border: 1px solid $color-border-strong;
    border-radius: $radius-pill;
    background-color: $color-surface;
    color: $color-ink;
    cursor: pointer;
    @include flex-center;

    &:hover {
      background-color: $color-surface-muted;
    }
  }

  &__body {
    flex: 1;
    overflow-y: auto;
    padding: $space-md $space-lg;
    display: flex;
    flex-direction: column;
    gap: $space-md;
  }

  &__empty {
    margin: auto 0;
    text-align: center;
    padding: $space-xl $space-md;
  }

  &__empty-title {
    font-size: 1.05rem;
    font-weight: 700;
    color: $color-ink;
    margin-bottom: $space-xs;
  }

  &__empty-desc {
    font-size: 0.9rem;
    color: $color-ink-muted;
  }

  &__list {
    list-style: none;
    margin: 0;
    padding: 0;
    display: flex;
    flex-direction: column;
    gap: $space-sm;
  }

  &__item {
    padding: $space-sm $space-md;
    border: 1px solid $color-border;
    border-radius: $radius-md;
    background-color: $color-bg;
    display: flex;
    flex-direction: column;
    gap: $space-sm;
  }

  &__item-top {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    gap: $space-sm;
  }

  &__item-name {
    font-size: 0.98rem;
    font-weight: 700;
    color: $color-ink;
  }

  &__tags {
    margin-top: $space-2xs;
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  &__tag {
    font-size: 0.76rem;
    padding: 2px 8px;
    border-radius: $radius-pill;
    background-color: $color-primary-light;
    color: $color-primary-dark;
  }

  &__item-note {
    margin-top: 6px;
    font-size: 0.8rem;
    color: $color-ink-secondary;
  }

  &__remove {
    border: none;
    background: transparent;
    color: $color-ink-muted;
    font-size: 0.8rem;
    cursor: pointer;

    &:hover {
      color: $color-danger;
    }
  }

  &__item-bottom {
    @include flex-between;
    gap: $space-sm;
  }

  &__price {
    font-weight: 700;
    color: $color-primary;
  }

  &__unit {
    font-weight: 400;
    font-size: 0.78rem;
    color: $color-ink-muted;
  }

  &__qty-controls {
    display: inline-flex;
    align-items: center;
    border: 1px solid $color-border-strong;
    border-radius: $radius-sm;
    background-color: $color-surface;
  }

  &__qty-btn {
    width: 30px;
    height: 30px;
    border: none;
    background: transparent;
    color: $color-ink;
    cursor: pointer;

    &:hover {
      background-color: $color-surface-muted;
    }
  }

  &__qty-val {
    min-width: 28px;
    text-align: center;
    font-size: 0.9rem;
    font-weight: 700;
  }

  &__order-note {
    display: flex;
    flex-direction: column;
    gap: $space-xs;
  }

  &__note-label {
    font-size: 0.88rem;
    font-weight: 600;
  }

  &__textarea {
    @include input-field;
    resize: vertical;
  }

  &__error {
    padding: $space-xs $space-sm;
    border-radius: $radius-sm;
    background-color: $color-danger-bg;
    color: $color-danger;
    font-size: 0.86rem;
    font-weight: 600;
  }

  &__footer {
    padding: $space-md $space-lg;
    border-top: 1px solid $color-border;
    background-color: $color-surface;
    display: flex;
    flex-direction: column;
    gap: $space-sm;
  }

  &__summary {
    @include flex-between;
    align-items: baseline;
  }

  &__summary-label {
    font-size: 0.84rem;
    color: $color-ink-secondary;
  }

  &__summary-amount {
    font-size: 1.35rem;
    color: $color-primary;
  }

  &__actions {
    display: flex;
    gap: $space-sm;
  }

  &__clear-btn {
    @include button-secondary;
  }

  &__submit-btn {
    @include button-primary;
    flex: 1;
    padding: 12px 18px;
  }
}

.drawer-fade-enter-active,
.drawer-fade-leave-active {
  transition: opacity $transition-base;
}

.drawer-fade-enter-from,
.drawer-fade-leave-to {
  opacity: 0;
}
</style>
