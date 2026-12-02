import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import api from '../api/client';
import {
  clearSavedLoginId,
  clearTokens,
  getAccessToken,
  getRefreshToken,
  saveLoginId,
  saveTokens,
} from './tokenStore';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [member, setMember] = useState(null);
  const [loading, setLoading] = useState(true);

  const loadMe = useCallback(async () => {
    const { data } = await api.get('/me');
    setMember(data);
    return data;
  }, []);

  // 앱 시작 시 저장된 토큰으로 자동 로그인
  useEffect(() => {
    if (!getAccessToken() && !getRefreshToken()) {
      setLoading(false);
      return;
    }
    loadMe()
      .catch(() => clearTokens())
      .finally(() => setLoading(false));
  }, [loadMe]);

  // 토큰 갱신 실패 시 로그아웃
  useEffect(() => {
    const onLogout = () => setMember(null);
    window.addEventListener('ssb:logout', onLogout);
    return () => window.removeEventListener('ssb:logout', onLogout);
  }, []);

  const login = useCallback(async ({ loginId, password, keepLogin, rememberId }) => {
    const { data } = await api.post('/auth/login', { loginId, password, keepLogin });
    saveTokens(data, keepLogin);
    if (rememberId) saveLoginId(loginId);
    else clearSavedLoginId();
    setMember(data.member);
    return data.member;
  }, []);

  const logout = useCallback(async () => {
    try {
      await api.post('/auth/logout', { refreshToken: getRefreshToken() });
    } catch {
      /* 서버 오류여도 기기에서는 로그아웃 */
    }
    clearTokens();
    setMember(null);
  }, []);

  const value = useMemo(
    () => ({
      member,
      loading,
      login,
      logout,
      reload: loadMe,
      setMember,
      isManager: member?.role === 'OWNER' || member?.role === 'MANAGER',
      isOwner: member?.role === 'OWNER',
    }),
    [member, loading, login, logout, loadMe]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export const useAuth = () => useContext(AuthContext);
