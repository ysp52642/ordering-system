import { http } from '@/api/http';
import type {
  AdminUserCreatePayload,
  AdminUserSummary,
  AdminUserUpdatePayload,
  PermissionItem,
  RoleItem,
  RoleUpsertPayload,
} from '@/types/rbac';

export const rbacApi = {
  async listPermissions(): Promise<PermissionItem[]> {
    const { data } = await http.get<PermissionItem[]>('/admin/rbac/permissions');
    return data;
  },

  async listRoles(): Promise<RoleItem[]> {
    const { data } = await http.get<RoleItem[]>('/admin/rbac/roles');
    return data;
  },

  async createRole(payload: RoleUpsertPayload): Promise<RoleItem> {
    const { data } = await http.post<RoleItem>('/admin/rbac/roles', payload);
    return data;
  },

  async updateRole(id: number, payload: RoleUpsertPayload): Promise<RoleItem> {
    const { data } = await http.put<RoleItem>(`/admin/rbac/roles/${id}`, payload);
    return data;
  },

  async updateRolePermissions(id: number, permissionCodes: string[]): Promise<RoleItem> {
    const { data } = await http.put<RoleItem>(`/admin/rbac/roles/${id}/permissions`, {
      permissionCodes,
    });
    return data;
  },

  async deleteRole(id: number): Promise<void> {
    await http.delete(`/admin/rbac/roles/${id}`);
  },

  async listUsers(): Promise<AdminUserSummary[]> {
    const { data } = await http.get<AdminUserSummary[]>('/admin/rbac/users');
    return data;
  },

  async createUser(payload: AdminUserCreatePayload): Promise<AdminUserSummary> {
    const { data } = await http.post<AdminUserSummary>('/admin/rbac/users', payload);
    return data;
  },

  async updateUser(id: number, payload: AdminUserUpdatePayload): Promise<AdminUserSummary> {
    const { data } = await http.put<AdminUserSummary>(`/admin/rbac/users/${id}`, payload);
    return data;
  },

  async toggleUserStatus(id: number, active: boolean): Promise<AdminUserSummary> {
    const { data } = await http.patch<AdminUserSummary>(`/admin/rbac/users/${id}/status`, {
      active,
    });
    return data;
  },

  async deleteUser(id: number): Promise<void> {
    await http.delete(`/admin/rbac/users/${id}`);
  },
};
