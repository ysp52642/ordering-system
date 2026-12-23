import { computed, ref, watch } from 'vue';
import { defineStore } from 'pinia';
import type { MenuItem } from '@/types/menu';
import type { CartItem, CreateOrderPayload, SelectedOption } from '@/types/order';

const CART_STORAGE_KEY = 'ordering_customer_cart_v1';
const TABLE_STORAGE_KEY = 'ordering_customer_table_v1';

function buildCartKey(
  menuItemId: number,
  selectedOptions: SelectedOption[],
  itemNote: string
): string {
  const optionSignature = [...selectedOptions]
    .sort((a, b) => `${a.groupId}:${a.choiceId}`.localeCompare(`${b.groupId}:${b.choiceId}`))
    .map((opt) => `${opt.groupId}=${opt.choiceId}`)
    .join('|');
  const normalizedNote = itemNote.trim();
  return `${menuItemId}::${optionSignature}::${normalizedNote}`;
}

function loadInitialCart(): CartItem[] {
  try {
    const raw = localStorage.getItem(CART_STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw) as CartItem[];
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export const useCartStore = defineStore('cart', () => {
  const tableCode = ref<string>(localStorage.getItem(TABLE_STORAGE_KEY) || '');
  const items = ref<CartItem[]>(loadInitialCart());

  watch(
    items,
    (next) => {
      localStorage.setItem(CART_STORAGE_KEY, JSON.stringify(next));
    },
    { deep: true }
  );

  watch(tableCode, (next) => {
    if (next) {
      localStorage.setItem(TABLE_STORAGE_KEY, next);
    } else {
      localStorage.removeItem(TABLE_STORAGE_KEY);
    }
  });

  const totalCount = computed(() =>
    items.value.reduce((sum, item) => sum + item.quantity, 0)
  );

  const totalAmount = computed(() =>
    items.value.reduce((sum, item) => sum + item.unitPrice * item.quantity, 0)
  );

  const isEmpty = computed(() => items.value.length === 0);

  function setTableCode(code: string) {
    tableCode.value = code.trim().toUpperCase();
  }

  function addItem(
    menuItem: MenuItem,
    selectedOptions: SelectedOption[],
    quantity: number,
    itemNote = ''
  ) {
    const cleanedNote = itemNote.trim();
    const cartKey = buildCartKey(menuItem.id, selectedOptions, cleanedNote);
    const optionDelta = selectedOptions.reduce((sum, opt) => sum + Number(opt.priceDelta), 0);
    const unitPrice = Number(menuItem.basePrice) + optionDelta;

    const existing = items.value.find((item) => item.cartKey === cartKey);
    if (existing) {
      existing.quantity += quantity;
      return;
    }

    items.value.push({
      cartKey,
      menuItemId: menuItem.id,
      itemName: menuItem.name,
      imageUrl: menuItem.imageUrl,
      basePrice: Number(menuItem.basePrice),
      unitPrice,
      quantity,
      selectedOptions: [...selectedOptions],
      itemNote: cleanedNote,
    });
  }

  function updateQuantity(cartKey: string, delta: number) {
    const target = items.value.find((item) => item.cartKey === cartKey);
    if (!target) return;
    const nextQty = target.quantity + delta;
    if (nextQty <= 0) {
      removeItem(cartKey);
    } else {
      target.quantity = nextQty;
    }
  }

  function removeItem(cartKey: string) {
    items.value = items.value.filter((item) => item.cartKey !== cartKey);
  }

  function clearCart() {
    items.value = [];
  }

  function toOrderPayload(orderNote: string): CreateOrderPayload {
    return {
      tableCode: tableCode.value,
      note: orderNote.trim() || undefined,
      items: items.value.map((item) => ({
        menuItemId: item.menuItemId,
        quantity: item.quantity,
        selectedOptions: item.selectedOptions.map((opt) => ({
          groupId: opt.groupId,
          choiceId: opt.choiceId,
        })),
        itemNote: item.itemNote || undefined,
      })),
    };
  }

  return {
    tableCode,
    items,
    totalCount,
    totalAmount,
    isEmpty,
    setTableCode,
    addItem,
    updateQuantity,
    removeItem,
    clearCart,
    toOrderPayload,
  };
});
