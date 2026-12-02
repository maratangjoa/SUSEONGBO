import axios from 'axios';
import { clearTokens, getAccessToken, getRefreshToken, updateTokens } from '../auth/tokenStore';

// 같은 서버 배포(방안 A)·개발 프록시는 '/api', 다른 도메인 배포(방안 B)는 .env 의 VITE_API_BASE 사용
const BASE = import.meta.env.VITE_API_BASE || '/api';

const api = axios.create({ baseURL: BASE, timeout: 15000 });

api.interceptors.request.use((config) => {
  const token = getAccessToken();
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

let refreshing = null;

const forceLogout = () => {
  clearTokens();
  window.dispatchEvent(new Event('ssb:logout'));
};

// 액세스 토큰(30분)이 만료되면 갱신 토큰으로 한 번 재발급 후 원래 요청 재시도
api.interceptors.response.use(
  (res) => res,
  async (error) => {
    const { config, response } = error;
    const isAuthCall = config?.url?.startsWith('/auth/');
    if (response?.status === 401 && config && !config._retry && !isAuthCall) {
      const refreshToken = getRefreshToken();
      if (!refreshToken) {
        forceLogout();
        return Promise.reject(error);
      }
      config._retry = true;
      try {
        refreshing =
          refreshing ||
          axios
            .post(`${BASE}/auth/refresh`, { refreshToken })
            .then((r) => updateTokens(r.data))
            .finally(() => {
              refreshing = null;
            });
        await refreshing;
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
