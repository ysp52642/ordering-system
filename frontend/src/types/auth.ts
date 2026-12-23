export interface AdminUserProfile {
  id: number;
  username: string;
  displayName: string;
  role: string;
  roleName: string;
  permissions: string[];
}

export interface LoginPayload {
  username: string;
  password: string;
}

export interface LoginResponse {
  token: string;
  tokenType: string;
  expiresInMs: number;
  user: AdminUserProfile;
}

export interface ApiErrorResponse {
  status: number;
  error: string;
  message: string;
  path: string;
  timestamp: string;
  fieldErrors?: Record<string, string> | null;
}
