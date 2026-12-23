import { http } from '@/api/http';
import type { MenuCategory, MenuItem, MenuItemUpsertPayload } from '@/types/menu';
import type { Order, OrderStatus } from '@/types/order';
import type { DiningTable, DiningTablePayload } from '@/types/table';

export const adminApi = {
  async listOrders(status?: OrderStatus): Promise<Order[]> {
    const { data } = await http.get<Order[]>('/admin/orders', {
      params: status ? { status } : undefined,
    });
    return data;
  },

  async updateOrderStatus(orderId: number, status: OrderStatus): Promise<Order> {
    const { data } = await http.patch<Order>(`/admin/orders/${orderId}/status`, { status });
    return data;
  },

  async listCategories(): Promise<MenuCategory[]> {
    const { data } = await http.get<MenuCategory[]>('/admin/menu/categories');
    return data;
  },

  async listMenuItems(): Promise<MenuItem[]> {
    const { data } = await http.get<MenuItem[]>('/admin/menu/items');
    return data;
  },

  async createMenuItem(payload: MenuItemUpsertPayload): Promise<MenuItem> {
    const { data } = await http.post<MenuItem>('/admin/menu/items', payload);
    return data;
  },

  async updateMenuItem(id: number, payload: MenuItemUpsertPayload): Promise<MenuItem> {
    const { data } = await http.put<MenuItem>(`/admin/menu/items/${id}`, payload);
    return data;
  },

  async toggleMenuItemAvailability(id: number, available: boolean): Promise<MenuItem> {
    const { data } = await http.patch<MenuItem>(`/admin/menu/items/${id}/availability`, { available });
    return data;
  },

  async deleteMenuItem(id: number): Promise<void> {
    await http.delete(`/admin/menu/items/${id}`);
  },

  async listTables(): Promise<DiningTable[]> {
    const { data } = await http.get<DiningTable[]>('/admin/tables');
    return data;
  },

  async createTable(payload: DiningTablePayload): Promise<DiningTable> {
    const { data } = await http.post<DiningTable>('/admin/tables', payload);
    return data;
  },

  async updateTable(id: number, payload: DiningTablePayload): Promise<DiningTable> {
    const { data } = await http.put<DiningTable>(`/admin/tables/${id}`, payload);
    return data;
  },

  async deleteTable(id: number): Promise<void> {
    await http.delete(`/admin/tables/${id}`);
  },
};
