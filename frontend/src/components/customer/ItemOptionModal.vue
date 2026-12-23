<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import type { MenuItem, OptionChoice, OptionGroup } from '@/types/menu';
import type { SelectedOption } from '@/types/order';

interface Props {
  item: MenuItem | null;
  visible: boolean;
}

const props = defineProps<Props>();

const emit = defineEmits<{
  (e: 'close'): void;
  (
    e: 'confirm',
    payload: {
      item: MenuItem;
      selectedOptions: SelectedOption[];
      quantity: number;
      itemNote: string;
    }
  ): void;
}>();

const selectedByGroup = ref<Record<string, string[]>>({});
const quantity = ref(1);
const itemNote = ref('');
const validationError = ref('');

watch(
  () => [props.visible, props.item] as const,
  ([visible, item]) => {
    if (!visible || !item) return;
    const initial: Record<string, string[]> = {};
    for (const group of item.optionsSchema || []) {
      if (group.required && group.type === 'SINGLE' && group.choices.length > 0) {
        initial[group.groupId] = [group.choices[0].choiceId];
      } else {
        initial[group.groupId] = [];
      }
    }
    selectedByGroup.value = initial;
    quantity.value = 1;
    itemNote.value = '';
    validationError.value = '';
  },
  { immediate: true }
);

function isChoiceSelected(groupId: string, choiceId: string): boolean {
  return (selectedByGroup.value[groupId] || []).includes(choiceId);
}

function toggleChoice(group: OptionGroup, choice: OptionChoice) {
  validationError.value = '';
  const current = selectedByGroup.value[group.groupId] || [];
  if (group.type === 'SINGLE') {
    selectedByGroup.value = {
      ...selectedByGroup.value,
      [group.groupId]: [choice.choiceId],
    };
    return;
  }

  const exists = current.includes(choice.choiceId);
  const next = exists
    ? current.filter((id) => id !== choice.choiceId)
    : [...current, choice.choiceId];
  selectedByGroup.value = {
    ...selectedByGroup.value,
    [group.groupId]: next,
  };
}

const resolvedOptions = computed<SelectedOption[]>(() => {
  if (!props.item) return [];
  const result: SelectedOption[] = [];
  for (const group of props.item.optionsSchema || []) {
    const selectedIds = selectedByGroup.value[group.groupId] || [];
    for (const choice of group.choices) {
      if (selectedIds.includes(choice.choiceId)) {
        result.push({
          groupId: group.groupId,
          groupName: group.name,
          choiceId: choice.choiceId,
          choiceName: choice.name,
          priceDelta: Number(choice.priceDelta),
        });
      }
    }
  }
  return result;
});

const unitPrice = computed(() => {
  if (!props.item) return 0;
  const delta = resolvedOptions.value.reduce((sum, opt) => sum + opt.priceDelta, 0);
  return Number(props.item.basePrice) + delta;
});

const totalPrice = computed(() => unitPrice.value * quantity.value);

function changeQty(delta: number) {
  quantity.value = Math.max(1, Math.min(20, quantity.value + delta));
}

function handleConfirm() {
  if (!props.item) return;
  for (const group of props.item.optionsSchema || []) {
    const chosen = selectedByGroup.value[group.groupId] || [];
    if (group.required && chosen.length === 0) {
      validationError.value = `請選擇必填規格「${group.name}」`;
      return;
    }
  }
  emit('confirm', {
    item: props.item,
    selectedOptions: resolvedOptions.value,
    quantity: quantity.value,
    itemNote: itemNote.value,
  });
}
</script>

<template>
  <Teleport to="body">
    <Transition name="modal-fade">
      <div v-if="visible && item" class="option-modal" @click.self="emit('close')">
        <div class="option-modal__dialog" role="dialog" aria-modal="true" :aria-label="item.name">
          <button type="button" class="option-modal__close" aria-label="關閉" @click="emit('close')">
            ✕
          </button>

          <div class="option-modal__hero">
            <img
              v-if="item.imageUrl"
              :src="item.imageUrl"
              :alt="item.name"
              class="option-modal__image"
            />
            <div v-else class="option-modal__image-placeholder">
              {{ item.name.slice(0, 1) }}
            </div>
            <div class="option-modal__hero-info">
              <span class="option-modal__category">{{ item.categoryName }}</span>
              <h2 class="option-modal__title">{{ item.name }}</h2>
              <p v-if="item.description" class="option-modal__desc">{{ item.description }}</p>
              <p class="option-modal__base-price">基本價 NT$ {{ Number(item.basePrice).toFixed(0) }}</p>
            </div>
          </div>

          <div class="option-modal__body">
            <div
              v-for="group in item.optionsSchema"
              :key="group.groupId"
              class="option-modal__group"
            >
              <div class="option-modal__group-header">
                <h3 class="option-modal__group-title">{{ group.name }}</h3>
                <span
                  class="option-modal__group-badge"
                  :class="{
                    'option-modal__group-badge--required': group.required,
                  }"
                >
                  {{ group.required ? '必選' : '選填' }} · {{ group.type === 'SINGLE' ? '單選' : '可複選' }}
                </span>
              </div>

              <div class="option-modal__choices">
                <button
                  v-for="choice in group.choices"
                  :key="choice.choiceId"
                  type="button"
                  class="option-modal__choice"
                  :class="{
                    'option-modal__choice--active': isChoiceSelected(group.groupId, choice.choiceId),
                  }"
                  @click="toggleChoice(group, choice)"
                >
                  <span class="option-modal__choice-name">{{ choice.name }}</span>
                  <span v-if="Number(choice.priceDelta) > 0" class="option-modal__choice-delta">
                    +NT$ {{ Number(choice.priceDelta).toFixed(0) }}
                  </span>
                </button>
              </div>
            </div>

            <div class="option-modal__note">
              <label for="item-note-input" class="option-modal__note-label">單品備註（選填）</label>
              <input
                id="item-note-input"
                v-model="itemNote"
                type="text"
                maxlength="120"
                class="option-modal__note-input"
                placeholder="例如：不要香菜、醬汁分開放"
              />
            </div>

            <p v-if="validationError" class="option-modal__error">{{ validationError }}</p>
          </div>

          <div class="option-modal__footer">
            <div class="option-modal__stepper">
              <button
                type="button"
                class="option-modal__step-btn"
                :disabled="quantity <= 1"
                @click="changeQty(-1)"
              >
                −
              </button>
              <span class="option-modal__qty">{{ quantity }}</span>
              <button type="button" class="option-modal__step-btn" @click="changeQty(1)">+</button>
            </div>

            <button type="button" class="option-modal__submit" @click="handleConfirm">
              <span>加入購物車</span>
              <span class="option-modal__submit-price">NT$ {{ totalPrice.toFixed(0) }}</span>
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style lang="scss" scoped>
.option-modal {
  position: fixed;
  inset: 0;
  z-index: $z-modal;
  background-color: rgba(31, 26, 23, 0.56);
  backdrop-filter: blur(3px);
  display: flex;
  align-items: flex-end;
  justify-content: center;
  padding: 0;

  @include respond-to(sm) {
    align-items: center;
    padding: $space-lg;
  }

  &__dialog {
    position: relative;
    width: 100%;
    max-width: 560px;
    max-height: 92vh;
    background-color: $color-surface;
    border-radius: $radius-lg $radius-lg 0 0;
    box-shadow: $shadow-lg;
    display: flex;
    flex-direction: column;
    overflow: hidden;

    @include respond-to(sm) {
      border-radius: $radius-lg;
    }
  }

  &__close {
    position: absolute;
    top: $space-sm;
    right: $space-sm;
    z-index: 2;
    width: 34px;
    height: 34px;
    border: none;
    border-radius: $radius-pill;
    background-color: rgba(31, 26, 23, 0.72);
    color: #ffffff;
    cursor: pointer;
    @include flex-center;
    transition: background-color $transition-fast;

    &:hover {
      background-color: $color-ink;
    }
  }

  &__hero {
    display: grid;
    grid-template-columns: 1fr;
    background-color: $color-surface-muted;
    border-bottom: 1px solid $color-border;

    @include respond-to(sm) {
      grid-template-columns: 180px 1fr;
    }
  }

  &__image {
    width: 100%;
    height: 170px;
    object-fit: cover;

    @include respond-to(sm) {
      height: 100%;
      min-height: 150px;
    }
  }

  &__image-placeholder {
    @include flex-center;
    height: 150px;
    background-color: $color-primary-light;
    color: $color-primary;
    font-family: $font-display;
    font-size: 2.5rem;
    font-weight: 700;
  }

  &__hero-info {
    padding: $space-md;
    display: flex;
    flex-direction: column;
    gap: $space-2xs;
  }

  &__category {
    display: inline-block;
    width: fit-content;
    padding: 2px 10px;
    border-radius: $radius-pill;
    background-color: $color-primary-light;
    color: $color-primary-dark;
    font-size: 0.76rem;
    font-weight: 600;
  }

  &__title {
    font-size: 1.25rem;
    font-weight: 700;
    color: $color-ink;
  }

  &__desc {
    font-size: 0.88rem;
    color: $color-ink-secondary;
  }

  &__base-price {
    margin-top: auto;
    font-size: 0.96rem;
    font-weight: 700;
    color: $color-primary;
  }

  &__body {
    padding: $space-md;
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: $space-lg;
  }

  &__group {
    display: flex;
    flex-direction: column;
    gap: $space-sm;
  }

  &__group-header {
    @include flex-between;
    gap: $space-xs;
  }

  &__group-title {
    font-size: 0.98rem;
    font-weight: 700;
    color: $color-ink;
  }

  &__group-badge {
    font-size: 0.76rem;
    font-weight: 600;
    padding: 2px 9px;
    border-radius: $radius-pill;
    background-color: $color-surface-muted;
    color: $color-ink-secondary;

    &--required {
      background-color: $color-primary-light;
      color: $color-primary-dark;
    }
  }

  &__choices {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(145px, 1fr));
    gap: $space-xs;
  }

  &__choice {
    @include flex-between;
    gap: $space-xs;
    padding: 10px 12px;
    border: 1.5px solid $color-border;
    border-radius: $radius-sm;
    background-color: $color-surface;
    color: $color-ink;
    font-size: 0.9rem;
    text-align: left;
    cursor: pointer;
    transition: border-color $transition-fast, background-color $transition-fast, color $transition-fast;

    &:hover {
      border-color: $color-primary;
    }

    &--active {
      border-color: $color-primary;
      background-color: $color-primary-light;
      color: $color-primary-dark;
      font-weight: 600;
    }
  }

  &__choice-delta {
    font-size: 0.8rem;
    color: $color-primary-dark;
    white-space: nowrap;
  }

  &__note {
    display: flex;
    flex-direction: column;
    gap: $space-xs;
  }

  &__note-label {
    font-size: 0.9rem;
    font-weight: 600;
    color: $color-ink;
  }

  &__note-input {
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

  &__footer {
    @include flex-between;
    gap: $space-md;
    padding: $space-md;
    border-top: 1px solid $color-border;
    background-color: $color-surface;
  }

  &__stepper {
    display: inline-flex;
    align-items: center;
    border: 1px solid $color-border-strong;
    border-radius: $radius-sm;
    overflow: hidden;
  }

  &__step-btn {
    width: 36px;
    height: 38px;
    border: none;
    background-color: $color-surface-muted;
    color: $color-ink;
    font-size: 1.15rem;
    cursor: pointer;

    &:hover:not(:disabled) {
      background-color: $color-border;
    }

    &:disabled {
      opacity: 0.45;
      cursor: not-allowed;
    }
  }

  &__qty {
    min-width: 36px;
    text-align: center;
    font-weight: 700;
  }

  &__submit {
    @include button-primary;
    flex: 1;
    justify-content: space-between;
    padding: 12px 18px;
  }

  &__submit-price {
    font-weight: 700;
  }
}

.modal-fade-enter-active,
.modal-fade-leave-active {
  transition: opacity $transition-base;
}

.modal-fade-enter-from,
.modal-fade-leave-to {
  opacity: 0;
}
</style>
