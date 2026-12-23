export type OrderStatus = 'PENDING' | 'PREPARING' | 'READY' | 'COMPLETED' | 'CANCELLED';

export interface SelectedOption {
  groupId: string;
  groupName: string;
  choiceId: string;
  choiceName: string;
  priceDelta: number;
}

export interface SelectedOptionRequest {
  groupId: string;
  choiceId: string;
}

export interface OrderItem {
  id: number;
  orderId: number;
  menuItemId: number | null;
  itemName: string;
  basePrice: number;
  unitPrice: number;
  quantity: number;
  subtotal: number;
  selectedOptions: SelectedOption[];
  itemNote: string | null;
}

export interface Order {
  id: number;
  orderNo: string;
  tableId: number;
  tableCode: string;
  status: OrderStatus;
  totalAmount: number;
  note: string | null;
  createdAt: string;
  updatedAt: string;
  items: OrderItem[];
}

export interface CreateOrderItemPayload {
  menuItemId: number;
  quantity: number;
  selectedOptions: SelectedOptionRequest[];
  itemNote?: string;
}

export interface CreateOrderPayload {
  tableCode: string;
  note?: string;
  items: CreateOrderItemPayload[];
}

export interface CartItem {
  cartKey: string;
  menuItemId: number;
  itemName: string;
  imageUrl: string | null;
  basePrice: number;
  unitPrice: number;
  quantity: number;
  selectedOptions: SelectedOption[];
  itemNote: string;
}
