import { useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../../api/client';
import ProfileFields, { profilePayload } from '../ProfileFields';
import AuthLayout from './AuthLayout';

export default function SignupPage() {
  const [form, setForm] = useState({ loginId: '', password: '', password2: '', name: '', birthYear: '', gender: '', email: '', preferredGames: [] });
  const [idOk, setIdOk] = useState(null);
  const [error, setError] = useState('');
  const [done, setDone] = useState('');
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const checkId = async () => {
    if (!/^[a-zA-Z0-9]{4,20}$/.test(form.loginId)) return setError('아이디는 영문·숫자 4~20자예요.');
    setError('');
    const { data } = await api.get('/auth/check-id', { params: { loginId: form.loginId } });
    setIdOk(data.available);
  };

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    if (idOk !== true) return setError('아이디 중복 확인을 해주세요.');
    if (form.password.length < 8) return setError('비밀번호는 8자 이상이에요.');
    if (form.password !== form.password2) return setError('비밀번호가 서로 달라요.');
    if (!/^\d{2}$/.test(form.birthYear)) return setError('연생 2자리를 입력해 주세요. (예: 98)');
    if (!form.gender) return setError('성별을 선택해 주세요.');
    setBusy(true);
    try {
      const { data } = await api.post('/auth/signup', {
        loginId: form.loginId.trim(), password: form.password, name: form.name.trim(), email: form.email.trim(),
        ...profilePayload(form),
      });
      setDone(data.message);
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  if (done) {
    return (
      <AuthLayout title="신청 완료!" sub="수성보에 오신 걸 환영해요">
        <p style={{ marginBottom: 16 }}>{done}</p>
        <Link to="/login" className="btn btn-primary btn-block">로그인 화면으로</Link>
      </AuthLayout>
    );
  }

  return (
    <AuthLayout title="회원가입" sub="방장 승인 후 이용할 수 있어요">
      <form onSubmit={submit}>
        <div className="field">
          <label>아이디</label>
          <div className="row">
            <input className="input" value={form.loginId} autoCapitalize="none" maxLength={20}
              onChange={(e) => { setForm({ ...form, loginId: e.target.value }); setIdOk(null); }} />
            <button type="button" className="btn btn-soft" onClick={checkId}>확인</button>
          </div>
          {idOk === true && <p className="success">사용할 수 있는 아이디예요.</p>}
          {idOk === false && <p className="error">이미 사용 중인 아이디예요.</p>}
        </div>
        <div className="two">
          <div className="field">
            <label>비밀번호</label>
            <input type="password" className="input" autoComplete="new-password" placeholder="8자 이상" value={form.password} onChange={set('password')} />
          </div>
          <div className="field">
            <label>비밀번호 확인</label>
            <input type="password" className="input" autoComplete="new-password" value={form.password2} onChange={set('password2')} />
          </div>
        </div>
        <ProfileFields form={form} setForm={setForm} />
        <div className="field">
          <label>이메일 (아이디·비밀번호 찾기용)</label>
          <input type="email" className="input" autoCapitalize="none" value={form.email} onChange={set('email')} />
        </div>
        {error && <p className="error">{error}</p>}
        <button className="btn btn-primary btn-block" disabled={busy}>{busy ? '처리 중…' : '가입 신청'}</button>
        <div className="auth-links"><Link to="/login">이미 계정이 있어요</Link></div>
      </form>
    </AuthLayout>
  );
}
