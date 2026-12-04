import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { errorMessage } from '../../api/client';
import { useAuth } from '../../auth/AuthContext';
import { getSavedEmail } from '../../auth/tokenStore';
import useInstall from '../../hooks/useInstall';
import Icon from '../../components/Icon';
import { LIMIT } from '../../utils/limits';
import AuthLayout from './AuthLayout';

export default function LoginPage() {
  const savedEmail = getSavedEmail();
  const [email, setEmail] = useState(savedEmail);
  const [password, setPassword] = useState('');
  const [rememberEmail, setRememberEmail] = useState(Boolean(savedEmail));
  const [keepLogin, setKeepLogin] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const { login } = useAuth();
  const install = useInstall();
  const navigate = useNavigate();
  const location = useLocation();

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      await login({ email: email.trim(), password, keepLogin, rememberEmail });
      navigate(location.state?.from || '/', { replace: true });
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <AuthLayout title="수성보" sub="수원 성인 보드게임 모임" big>
      <form onSubmit={submit}>
        <div className="field">
          <label htmlFor="email">이메일</label>
          <input id="email" type="email" className="input" autoComplete="username" autoCapitalize="none"
            maxLength={LIMIT.email} value={email} onChange={(e) => setEmail(e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="password">비밀번호</label>
          <input id="password" type="password" className="input" autoComplete="current-password"
            maxLength={LIMIT.password} value={password} onChange={(e) => setPassword(e.target.value)} />
        </div>
        <div className="auth-options">
          <label className="check"><input type="checkbox" checked={rememberEmail} onChange={(e) => setRememberEmail(e.target.checked)} />이메일 저장 30일</label>
          <label className="check"><input type="checkbox" checked={keepLogin} onChange={(e) => setKeepLogin(e.target.checked)} />로그인 유지 30일</label>
        </div>
        {error && <p className="error">{error}</p>}
        <button className="btn btn-primary btn-block" disabled={busy || !email || !password}>
          {busy ? '들어가는 중…' : '로그인'}
        </button>
        {install.canPrompt && (
          <button type="button" className="btn btn-block btn-ghost" style={{ marginTop: 8 }} onClick={install.prompt}>
            <Icon name="download" size={18} /> 앱으로 설치하기
          </button>
        )}
        <div className="auth-links">
          <Link to="/signup">회원가입</Link>
          <Link to="/reset-password">비밀번호 재설정</Link>
        </div>
      </form>
    </AuthLayout>
  );
}
