import axios, { AxiosError } from 'axios';
import type { ApiErrorResponse } from '@/types/auth';

export const AUTH_TOKEN_KEY = 'ordering_admin_token';

export const http = axios.create({
  baseURL: '/api/v1',
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
});

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(AUTH_TOKEN_KEY);
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

http.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiErrorResponse>) => {
    const status = error.response?.status;
    if (status === 401 && window.location.pathname.startsWith('/admin') && window.location.pathname !== '/admin/login') {
      localStorage.removeItem(AUTH_TOKEN_KEY);
      window.location.href = '/admin/login';
    }
    const message =
      error.response?.data?.message ||
      error.message ||
      '網路連線異常，請稍後再試';
    return Promise.reject(new Error(message));
  }
);
