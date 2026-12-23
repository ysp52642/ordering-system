import { http } from '@/api/http';
import type { AdminUserProfile, LoginPayload, LoginResponse } from '@/types/auth';

export const authApi = {
  async login(payload: LoginPayload): Promise<LoginResponse> {
    const { data } = await http.post<LoginResponse>('/auth/login', payload);
    return data;
  },

  async me(): Promise<AdminUserProfile> {
    const { data } = await http.get<AdminUserProfile>('/auth/me');
    return data;
  },
};
