export interface PermissionItem {
  id: number;
  code: string;
  name: string;
  module: 'KITCHEN' | 'MENU' | 'TABLE' | 'SECURITY' | string;
  description: string | null;
  sortOrder: number;
}

export interface RoleItem {
  id: number;
  code: string;
  name: string;
  description: string | null;
  system: boolean;
  createdAt: string;
  updatedAt: string;
  permissionCodes: string[];
}

export interface RoleUpsertPayload {
  code: string;
  name: string;
  description: string;
  permissionCodes: string[];
}

export interface AdminUserSummary {
  id: number;
  username: string;
  displayName: string;
  role: string;
  roleName: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface AdminUserCreatePayload {
  username: string;
  password: string;
  displayName: string;
  role: string;
  active: boolean;
}

export interface AdminUserUpdatePayload {
  displayName: string;
  role: string;
  active: boolean;
  newPassword?: string;
}
