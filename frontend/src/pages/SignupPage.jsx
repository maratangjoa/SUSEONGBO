import { useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import ProfileFields, { profilePayload } from './ProfileFields';
import './AuthPages.css';

export default function SignupPage() {
  const [form, setForm] = useState({
    loginId: '', password: '', passwordConfirm: '', name: '', birthYear: '', gender: '', email: '', preferredGames: [],
  });
  const [idCheck, setIdCheck] = useState(null); // true / false / null
  const [error, setError] = useState('');
  const [done, setDone] = useState('');
  const [busy, setBusy] = useState(false);

  const checkId = async () => {
    if (!/^[a-zA-Z0-9]{4,20}$/.test(form.loginId)) return setError('아이디는 영문·숫자 4~20자입니다.');
    setError('');
    const { data } = await api.get('/auth/check-id', { params: { loginId: form.loginId } });
    setIdCheck(data.available);
  };

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    if (idCheck !== true) return setError('아이디 중복 확인을 해주세요.');
    if (form.password.length < 8) return setError('비밀번호는 8자 이상입니다.');
    if (form.password !== form.passwordConfirm) return setError('비밀번호가 서로 다릅니다.');
    if (!/^\d{2}$/.test(form.birthYear)) return setError('출생연도 뒤 2자리를 입력해 주세요. (예: 98)');
    if (!form.gender) return setError('성별을 선택해 주세요.');
    setBusy(true);
    try {
      const { data } = await api.post('/auth/signup', {
        loginId: form.loginId.trim(),
        password: form.password,
        name: form.name.trim(),
        email: form.email.trim(),
        ...profilePayload(form),
      });
      setDone(data.message);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  if (done) {
    return (
      <div className="auth-page">
        <div className="card">
          <h1 className="auth-title">가입 신청 완료 🎉</h1>
          <p>{done}</p>
          <Link to="/login" className="btn btn-primary btn-block">로그인 화면으로</Link>
        </div>
      </div>
    );
  }

  return (
    <div className="auth-page">
      <h1 className="auth-title">회원가입</h1>
      <form className="card" onSubmit={submit}>
        <div className="field">
          <label>아이디</label>
          <div className="inline">
            <input className="input" value={form.loginId} autoCapitalize="none" maxLength={20}
              onChange={(e) => { setForm({ ...form, loginId: e.target.value }); setIdCheck(null); }} />
            <button type="button" className="btn" style={{ flex: '0 0 auto' }} onClick={checkId}>중복 확인</button>
          </div>
          {idCheck === true && <p className="ok-text">사용할 수 있는 아이디입니다.</p>}
          {idCheck === false && <p className="error-text">이미 사용 중인 아이디입니다.</p>}
        </div>
        <div className="field">
          <label>비밀번호 (8자 이상)</label>
          <input type="password" className="input" autoComplete="new-password" value={form.password}
            onChange={(e) => setForm({ ...form, password: e.target.value })} />
        </div>
        <div className="field">
          <label>비밀번호 확인</label>
          <input type="password" className="input" autoComplete="new-password" value={form.passwordConfirm}
            onChange={(e) => setForm({ ...form, passwordConfirm: e.target.value })} />
        </div>
        <ProfileFields form={form} setForm={setForm} />
        <div className="field">
          <label>이메일 (아이디·비밀번호 찾기용)</label>
          <input type="email" className="input" autoCapitalize="none" value={form.email}
            onChange={(e) => setForm({ ...form, email: e.target.value })} />
        </div>
        {error && <p className="error-text">{error}</p>}
        <button className="btn btn-primary btn-block" disabled={busy}>{busy ? '처리 중…' : '가입 신청'}</button>
        <div className="auth-links">
          <Link to="/login">이미 계정이 있어요</Link>
        </div>
      </form>
    </div>
  );
}
