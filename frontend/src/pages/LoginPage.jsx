import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { getSavedLoginId } from '../auth/tokenStore';
import './AuthPages.css';

export default function LoginPage() {
  const savedId = getSavedLoginId();
  const [loginId, setLoginId] = useState(savedId);
  const [password, setPassword] = useState('');
  const [rememberId, setRememberId] = useState(Boolean(savedId));
  const [keepLogin, setKeepLogin] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      await login({ loginId: loginId.trim(), password, keepLogin, rememberId });
      navigate(location.state?.from || '/', { replace: true });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-logo">
        <span className="pill">SSB</span>
        <p>수성보 모임 스케줄러</p>
      </div>
      <form className="card" onSubmit={submit}>
        <div className="field">
          <label htmlFor="loginId">아이디</label>
          <input id="loginId" className="input" autoComplete="username" autoCapitalize="none"
            value={loginId} onChange={(e) => setLoginId(e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="password">비밀번호</label>
          <input id="password" type="password" className="input" autoComplete="current-password"
            value={password} onChange={(e) => setPassword(e.target.value)} />
        </div>
        <div className="auth-options">
          <label className="check">
            <input type="checkbox" checked={rememberId} onChange={(e) => setRememberId(e.target.checked)} />
            아이디 저장 (30일)
          </label>
          <label className="check">
            <input type="checkbox" checked={keepLogin} onChange={(e) => setKeepLogin(e.target.checked)} />
            로그인 유지 (30일)
          </label>
        </div>
        {error && <p className="error-text">{error}</p>}
        <button className="btn btn-primary btn-block" disabled={busy || !loginId || !password}>
          {busy ? '로그인 중…' : '로그인'}
        </button>
        <div className="auth-links">
          <Link to="/signup">회원가입</Link>
          <Link to="/find-id">아이디 찾기</Link>
          <Link to="/reset-password">비밀번호 재설정</Link>
        </div>
      </form>
      <p className="hint" style={{ textAlign: 'center' }}>공용 기기에서는 '로그인 유지'를 체크하지 마세요.</p>
    </div>
  );
}
