import { useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import './AuthPages.css';

export default function ResetPasswordPage() {
  const [step, setStep] = useState(1);
  const [loginId, setLoginId] = useState('');
  const [email, setEmail] = useState('');
  const [code, setCode] = useState('');
  const [pw, setPw] = useState('');
  const [pw2, setPw2] = useState('');
  const [msg, setMsg] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const request = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const { data } = await api.post('/auth/password-reset/request', { loginId: loginId.trim(), email: email.trim() });
      setMsg(data.message);
      setStep(2);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const confirm = async (e) => {
    e.preventDefault();
    setError('');
    if (pw.length < 8) return setError('비밀번호는 8자 이상입니다.');
    if (pw !== pw2) return setError('비밀번호가 서로 다릅니다.');
    setBusy(true);
    try {
      const { data } = await api.post('/auth/password-reset/confirm', { loginId: loginId.trim(), code: code.trim(), newPassword: pw });
      setMsg(data.message);
      setStep(3);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-page">
      <h1 className="auth-title">비밀번호 재설정</h1>
      {step === 1 && (
        <form className="card" onSubmit={request}>
          <div className="field">
            <label>아이디</label>
            <input className="input" autoCapitalize="none" value={loginId} onChange={(e) => setLoginId(e.target.value)} />
          </div>
          <div className="field">
            <label>가입한 이메일</label>
            <input type="email" className="input" autoCapitalize="none" value={email} onChange={(e) => setEmail(e.target.value)} />
          </div>
          {error && <p className="error-text">{error}</p>}
          <button className="btn btn-primary btn-block" disabled={busy || !loginId || !email}>인증코드 받기</button>
        </form>
      )}
      {step === 2 && (
        <form className="card" onSubmit={confirm}>
          <p className="ok-text">{msg}</p>
          <div className="field">
            <label>인증코드 6자리</label>
            <input className="input" inputMode="numeric" maxLength={6} value={code}
              onChange={(e) => setCode(e.target.value.replace(/\D/g, ''))} />
          </div>
          <div className="field">
            <label>새 비밀번호 (8자 이상)</label>
            <input type="password" className="input" autoComplete="new-password" value={pw} onChange={(e) => setPw(e.target.value)} />
          </div>
          <div className="field">
            <label>새 비밀번호 확인</label>
            <input type="password" className="input" autoComplete="new-password" value={pw2} onChange={(e) => setPw2(e.target.value)} />
          </div>
          {error && <p className="error-text">{error}</p>}
          <button className="btn btn-primary btn-block" disabled={busy || code.length !== 6}>비밀번호 변경</button>
          <button type="button" className="btn btn-block" style={{ marginTop: 8 }} onClick={() => setStep(1)}>코드 다시 받기</button>
        </form>
      )}
      {step === 3 && (
        <div className="card">
          <p className="ok-text">{msg}</p>
          <Link to="/login" className="btn btn-primary btn-block">로그인하기</Link>
        </div>
      )}
      <div className="auth-links">
        <Link to="/login">로그인</Link>
        <Link to="/find-id">아이디 찾기</Link>
      </div>
    </div>
  );
}
