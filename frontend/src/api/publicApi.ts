import { http } from '@/api/http';
import type { PublicMenuResponse } from '@/types/menu';
import type { CreateOrderPayload, Order } from '@/types/order';
import type { DiningTable } from '@/types/table';

export const publicApi = {
  async listTables(): Promise<DiningTable[]> {
    const { data } = await http.get<DiningTable[]>('/public/tables');
    return data;
  },

  async getTable(tableCode: string): Promise<DiningTable> {
    const { data } = await http.get<DiningTable>(`/public/tables/${encodeURIComponent(tableCode)}`);
    return data;
  },

  async getMenu(): Promise<PublicMenuResponse> {
    const { data } = await http.get<PublicMenuResponse>('/public/menu');
    return data;
  },

  async createOrder(payload: CreateOrderPayload): Promise<Order> {
    const { data } = await http.post<Order>('/public/orders', payload);
    return data;
  },

  async getOrderStatus(orderNo: string): Promise<Order> {
    const { data } = await http.get<Order>(`/public/orders/${encodeURIComponent(orderNo)}`);
    return data;
  },
};
