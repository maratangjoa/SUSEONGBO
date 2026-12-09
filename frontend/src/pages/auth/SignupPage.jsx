import { useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../../api/client';
import { LIMIT } from '../../utils/limits';
import ProfileFields, { profilePayload } from '../ProfileFields';
import EmailTypoHint from '../../components/EmailTypoHint';
import { suggestEmail } from '../../utils/emailTypo';
import AuthLayout from './AuthLayout';

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export default function SignupPage() {
  const [form, setForm] = useState({ email: '', password: '', password2: '', name: '', birthYear: '', gender: '', preferredGames: [] });
  const [emailCheck, setEmailCheck] = useState(null); // { available, reason }
  const [error, setError] = useState('');
  const [done, setDone] = useState('');
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  // 회원 + 이전 회원(탈퇴·추방·가입 거절) 기록을 서버가 함께 확인
  const checkEmail = async () => {
    if (!EMAIL_RE.test(form.email.trim())) return setError('이메일 형식이 올바르지 않아요.');
    setError('');
    try {
      const { data } = await api.get('/auth/check-email', { params: { email: form.email.trim() } });
      setEmailCheck(data);
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    if (suggestEmail(form.email)) return setError('이메일 주소에 오타가 있는 것 같아요. 다시 확인해 주세요.');
    if (emailCheck?.available !== true) return setError('이메일 중복 확인을 해주세요.');
    if (form.password.length < 8) return setError('비밀번호는 8자 이상이에요.');
    if (form.password !== form.password2) return setError('비밀번호가 서로 달라요.');
    if (!/^\d{2}$/.test(form.birthYear)) return setError('연생 2자리를 입력해 주세요. (예: 98)');
    if (!form.gender) return setError('성별을 선택해 주세요.');
    setBusy(true);
    try {
      const { data } = await api.post('/auth/signup', {
        email: form.email.trim(), password: form.password, name: form.name.trim(), ...profilePayload(form),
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
          <label>이메일 (로그인할 때 써요)</label>
          <div className="row">
            <input type="email" className="input" autoCapitalize="none" maxLength={LIMIT.email} value={form.email}
              placeholder="예: suseongbo@gmail.com"
              onChange={(e) => { setForm({ ...form, email: e.target.value }); setEmailCheck(null); }} />
            <button type="button" className="btn btn-soft" onClick={checkEmail}>확인</button>
          </div>
          <EmailTypoHint email={form.email} onFix={(fixed) => { setForm({ ...form, email: fixed }); setEmailCheck(null); }} />
          {emailCheck?.available === true && <p className="success">사용할 수 있는 이메일이에요.</p>}
          {emailCheck?.available === false && <p className="error">{emailCheck.reason}</p>}
        </div>
        <div className="two">
          <div className="field">
            <label>비밀번호</label>
            <input type="password" className="input" autoComplete="new-password" placeholder="8자 이상"
              maxLength={LIMIT.password} value={form.password} onChange={set('password')} />
          </div>
          <div className="field">
            <label>비밀번호 확인</label>
            <input type="password" className="input" autoComplete="new-password"
              maxLength={LIMIT.password} value={form.password2} onChange={set('password2')} />
          </div>
        </div>
        <ProfileFields form={form} setForm={setForm} />
        {error && <p className="error">{error}</p>}
        <button className="btn btn-primary btn-block" disabled={busy}>{busy ? '처리 중…' : '가입 신청'}</button>
        <div className="auth-links"><Link to="/login">이미 계정이 있어요</Link></div>
      </form>
    </AuthLayout>
  );
}
