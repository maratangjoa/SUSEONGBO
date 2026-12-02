import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { errorMessage } from '../../api/client';
import { useAuth } from '../../auth/AuthContext';
import { getSavedLoginId } from '../../auth/tokenStore';
import useInstall from '../../hooks/useInstall';
import Icon from '../../components/Icon';
import AuthLayout from './AuthLayout';

export default function LoginPage() {
  const savedId = getSavedLoginId();
  const [loginId, setLoginId] = useState(savedId);
  const [password, setPassword] = useState('');
  const [rememberId, setRememberId] = useState(Boolean(savedId));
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
      await login({ loginId: loginId.trim(), password, keepLogin, rememberId });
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
          <label htmlFor="loginId">아이디</label>
          <input id="loginId" className="input" autoComplete="username" autoCapitalize="none" value={loginId}
            onChange={(e) => setLoginId(e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="password">비밀번호</label>
          <input id="password" type="password" className="input" autoComplete="current-password" value={password}
            onChange={(e) => setPassword(e.target.value)} />
        </div>
        <div className="auth-options">
          <label className="check"><input type="checkbox" checked={rememberId} onChange={(e) => setRememberId(e.target.checked)} />아이디 저장 30일</label>
          <label className="check"><input type="checkbox" checked={keepLogin} onChange={(e) => setKeepLogin(e.target.checked)} />로그인 유지 30일</label>
        </div>
        {error && <p className="error">{error}</p>}
        <button className="btn btn-frog btn-block" disabled={busy || !loginId || !password}>
          {busy ? '들어가는 중…' : '개굴! 입장하기'}
        </button>
        {install.canPrompt && (
          <button type="button" className="btn btn-block btn-ghost" style={{ marginTop: 8 }} onClick={install.prompt}>
            <Icon name="download" size={18} /> 앱으로 설치하기
          </button>
        )}
        <div className="auth-links">
          <Link to="/signup">회원가입</Link>
          <Link to="/find-id">아이디 찾기</Link>
          <Link to="/reset-password">비밀번호 재설정</Link>
        </div>
      </form>
    </AuthLayout>
  );
}
