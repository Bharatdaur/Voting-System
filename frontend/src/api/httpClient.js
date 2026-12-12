import axios from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '';

let inMemoryCsrfToken = null;
let refreshPromise = null;

export const http = axios.create({
  baseURL: API_BASE_URL,
  withCredentials: true,
  withXSRFToken: true,
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
  headers: {
    'Content-Type': 'application/json',
  },
});

export async function ensureCsrfToken() {
  const res = await http.get('/api/auth/csrf');
  if (res.data?.token) {
    inMemoryCsrfToken = res.data.token;
  }
  return inMemoryCsrfToken;
}

function readCookie(name) {
  const match = document.cookie.match(new RegExp('(?:^|; )' + name + '=([^;]*)'));
  return match ? decodeURIComponent(match[1]) : null;
}

http.interceptors.request.use(async (config) => {
  const method = (config.method || 'get').toUpperCase();
  if (['POST', 'PUT', 'PATCH', 'DELETE'].includes(method)) {
    let cookieToken = readCookie('XSRF-TOKEN');
    let token = cookieToken || inMemoryCsrfToken;
    if (!token && !config.url?.includes('/api/auth/csrf')) {
      token = await ensureCsrfToken();
    }
    if (token) {
      config.headers['X-XSRF-TOKEN'] = token;
    }
  }
  return config;
});

http.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config;
    const status = error.response?.status;
    const url = original?.url || '';

    const isAuthLifecycleEndpoint =
      url.includes('/api/auth/login') ||
      url.includes('/api/auth/refresh') ||
      url.includes('/api/auth/register') ||
      url.includes('/api/auth/logout') ||
      url.includes('/api/auth/me');

    if (status === 401 && original && !original._retry && !isAuthLifecycleEndpoint) {
      original._retry = true;
      try {
        if (!refreshPromise) {
          refreshPromise = http.post('/api/auth/refresh').finally(() => {
            refreshPromise = null;
          });
        }
        await refreshPromise;
        return http(original);
      } catch (refreshError) {
        return Promise.reject(refreshError);
      }
    }

    return Promise.reject(error);
  }
);

export function getErrorMessage(error, fallback = 'An unexpected error occurred.') {
  const data = error?.response?.data;
  if (data?.fieldErrors) {
    const first = Object.values(data.fieldErrors)[0];
    if (first) return first;
  }
  return data?.message || error?.message || fallback;
}
