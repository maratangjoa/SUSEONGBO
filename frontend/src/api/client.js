import axios from 'axios';
import { clearTokens, getAccessToken, setAccessToken } from '../auth/tokenStore';

// 같은 서버 배포(방안 A)·개발 프록시는 '/api', 다른 도메인 배포(방안 B)는 .env 의 VITE_API_BASE 사용
const BASE = import.meta.env.VITE_API_BASE || '/api';

// X-Requested-With: 쿠키로 인증하는 요청이 우리 앱에서 온 것임을 표시 (CSRF 방지)
const COMMON = { baseURL: BASE, timeout: 15000, withCredentials: true, headers: { 'X-Requested-With': 'XMLHttpRequest' } };

const api = axios.create(COMMON);
const raw = axios.create(COMMON);

api.interceptors.request.use((config) => {
  const token = getAccessToken();
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

let refreshing = null;

/** 쿠키(갱신 토큰)로 새 접근 토큰 받기. 동시에 여러 번 불려도 한 번만 요청 */
export function refreshAccessToken() {
  refreshing =
    refreshing ||
    raw
      .post('/auth/refresh')
      .then((r) => {
        setAccessToken(r.data.accessToken);
        return r.data;
      })
      .finally(() => {
        refreshing = null;
      });
  return refreshing;
}

const forceLogout = () => {
  clearTokens();
  window.dispatchEvent(new Event('ssb:logout'));
};

// 접근 토큰(30분)이 만료되면 쿠키로 한 번 재발급 후 원래 요청 재시도
api.interceptors.response.use(
  (res) => res,
  async (error) => {
    const { config, response } = error;
    const isAuthCall = config?.url?.startsWith('/auth/');
    if (response?.status === 401 && config && !config._retry && !isAuthCall) {
      config._retry = true;
      try {
        await refreshAccessToken();
        return api(config);
      } catch (e) {
        forceLogout();
        return Promise.reject(e);
      }
    }
    return Promise.reject(error);
  }
);

export const errorMessage = (e) =>
  e?.response?.data?.message || (e?.code === 'ECONNABORTED' ? '응답이 늦어요. 다시 시도해 주세요.' : '네트워크 오류가 발생했습니다.');

export default api;
