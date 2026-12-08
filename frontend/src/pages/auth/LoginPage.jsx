import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import api, { errorMessage } from '../../api/client';
import { useAuth } from '../../auth/AuthContext';
import { getSavedEmail } from '../../auth/tokenStore';
import useInstall from '../../hooks/useInstall';
import ContactInfo from '../../components/ContactInfo';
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
  const [dormant, setDormant] = useState(null); // null | 'DORMANT' | 'DORMANT_REQUESTED'
  const [notice, setNotice] = useState('');
  const { login } = useAuth();
  const install = useInstall();
  const navigate = useNavigate();
  const location = useLocation();

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    setNotice('');
    setDormant(null);
    try {
      await login({ email: email.trim(), password, keepLogin, rememberEmail });
      navigate(location.state?.from || '/', { replace: true });
    } catch (err) {
      const code = err?.response?.data?.code;
      if (code === 'DORMANT' || code === 'DORMANT_REQUESTED') setDormant(code);
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  /** 휴면 해제 요청: 방금 입력한 이메일·비밀번호로 본인 확인 */
  const requestRelease = async () => {
    setBusy(true);
    try {
      const { data } = await api.post('/auth/dormant-release', { email: email.trim(), password });
      setNotice(data.message);
      setError('');
      setDormant('DORMANT_REQUESTED');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <AuthLayout title="수성보" sub="수원 성인 보드게임 모임" big>
      <form onSubmit={submit}>
        {/* 이메일·비밀번호를 한 상자로 묶음 (네이버 로그인 방식). 라벨은 화면 읽기 프로그램용 */}
        <div className="auth-group">
          <div className="auth-input">
            <Icon name="user" size={20} />
            <label htmlFor="email" className="sr-only">이메일</label>
            <input id="email" type="email" className="input" autoComplete="username" autoCapitalize="none" placeholder="이메일"
              maxLength={LIMIT.email} value={email} onChange={(e) => setEmail(e.target.value)} />
          </div>
          <div className="auth-input">
            <Icon name="lock" size={20} />
            <label htmlFor="password" className="sr-only">비밀번호</label>
            <input id="password" type="password" className="input" autoComplete="current-password" placeholder="비밀번호"
              maxLength={LIMIT.password} value={password} onChange={(e) => setPassword(e.target.value)} />
          </div>
        </div>
        <div className="auth-options">
          <label className="check"><input type="checkbox" checked={rememberEmail} onChange={(e) => setRememberEmail(e.target.checked)} />이메일 저장 30일</label>
          <label className="check"><input type="checkbox" checked={keepLogin} onChange={(e) => setKeepLogin(e.target.checked)} />로그인 유지 30일</label>
        </div>
        {error && <p className="error">{error}</p>}
        {dormant && (
          <div className="dormant-box">
            <b>💤 휴면 계정</b>
            <p>마지막 출석(벙·공식일정 참석) 후 30일이 지나 휴면 상태가 되었어요.</p>
            {dormant === 'DORMANT'
              ? <button type="button" className="btn btn-block btn-ink" disabled={busy} onClick={requestRelease}>휴면 해제 요청하기</button>
              : <p className="tiny">해제 요청이 접수됐어요. 방장·부방장이 확인하면 다시 로그인할 수 있어요.</p>}
          </div>
        )}
        {notice && <p className="tiny" style={{ color: 'var(--primary-dark)', margin: '0 0 10px' }}>{notice}</p>}
        <button className="btn btn-primary btn-block" disabled={busy || !email || !password}>
          {busy ? '들어가는 중…' : '로그인'}
        </button>
        {install.canPrompt && (
          <button type="button" className="btn btn-block btn-ghost" style={{ marginTop: 8 }} onClick={install.prompt}>
            <Icon name="download" size={18} /> 앱으로 설치하기
          </button>
        )}
        <div className="auth-links">
          <Link to="/reset-password">비밀번호 재설정</Link>
          <Link to="/signup">회원가입</Link>
        </div>
        <details className="login-contact">
          <summary>문의하기 & 버그 제보</summary>
          <ContactInfo compact />
        </details>
      </form>
    </AuthLayout>
  );
}
