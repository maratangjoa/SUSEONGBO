import { useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../../api/client';
import AuthLayout from './AuthLayout';

export default function ResetPasswordPage() {
  const [step, setStep] = useState(1);
  const [f, setF] = useState({ loginId: '', email: '', code: '', pw: '', pw2: '' });
  const [msg, setMsg] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setF({ ...f, [k]: k === 'code' ? e.target.value.replace(/\D/g, '') : e.target.value });

  const run = async (fn) => {
    setError('');
    setBusy(true);
    try {
      await fn();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const request = (e) => {
    e.preventDefault();
    run(async () => {
      const { data } = await api.post('/auth/password-reset/request', { loginId: f.loginId.trim(), email: f.email.trim() });
      setMsg(data.message);
      setStep(2);
    });
  };
  const confirm = (e) => {
    e.preventDefault();
    if (f.pw.length < 8) return setError('비밀번호는 8자 이상이에요.');
    if (f.pw !== f.pw2) return setError('비밀번호가 서로 달라요.');
    return run(async () => {
      const { data } = await api.post('/auth/password-reset/confirm', { loginId: f.loginId.trim(), code: f.code, newPassword: f.pw });
      setMsg(data.message);
      setStep(3);
    });
  };

  return (
    <AuthLayout title="비밀번호 재설정">
      {step === 1 && (
        <form onSubmit={request}>
          <div className="field"><label>아이디</label><input className="input" autoCapitalize="none" value={f.loginId} onChange={set('loginId')} /></div>
          <div className="field"><label>가입한 이메일</label><input type="email" className="input" autoCapitalize="none" value={f.email} onChange={set('email')} /></div>
          {error && <p className="error">{error}</p>}
          <button className="btn btn-primary btn-block" disabled={busy || !f.loginId || !f.email}>인증코드 받기</button>
        </form>
      )}
      {step === 2 && (
        <form onSubmit={confirm}>
          <p className="success">{msg}</p>
          <div className="field"><label>인증코드 6자리</label><input className="input" inputMode="numeric" maxLength={6} value={f.code} onChange={set('code')} /></div>
          <div className="field"><label>새 비밀번호</label><input type="password" className="input" autoComplete="new-password" placeholder="8자 이상" value={f.pw} onChange={set('pw')} /></div>
          <div className="field"><label>새 비밀번호 확인</label><input type="password" className="input" autoComplete="new-password" value={f.pw2} onChange={set('pw2')} /></div>
          {error && <p className="error">{error}</p>}
          <button className="btn btn-primary btn-block" disabled={busy || f.code.length !== 6}>변경하기</button>
          <button type="button" className="btn btn-ghost btn-block" onClick={() => setStep(1)}>코드 다시 받기</button>
        </form>
      )}
      {step === 3 && (<><p className="success">{msg}</p><Link to="/login" className="btn btn-primary btn-block">로그인하기</Link></>)}
      {step !== 3 && <div className="auth-links"><Link to="/login">로그인</Link><Link to="/find-id">아이디 찾기</Link></div>}
    </AuthLayout>
  );
}
