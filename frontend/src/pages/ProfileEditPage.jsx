import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { twoDigitYear } from '../utils/format';
import ProfileFields, { profilePayload } from './ProfileFields';
import EmailTypoHint from '../components/EmailTypoHint';
import { emailProblem } from '../utils/emailTypo';
import { LIMIT } from '../utils/limits';

const BIO_MAX = LIMIT.bio;

/** 내 프로필 수정 (이름은 방장만 변경) */
export default function ProfileEditPage() {
  const { member, setMember } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({
    name: member.name, birthYear: twoDigitYear(member.birthYear), gender: member.gender,
    preferredGames: member.preferredGames, bio: member.bio || '', profilePublic: member.profilePublic, email: member.email,
  });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const save = async (e) => {
    e.preventDefault();
    setError('');
    if (!/^\d{2}$/.test(form.birthYear)) return setError('연생 2자리를 입력해 주세요. (예: 98)');
    // 이메일을 바꿀 때만 검사 (서버와 같은 규칙)
    if (form.email.trim().toLowerCase() !== (member.email || '').toLowerCase()) {
      const problem = emailProblem(form.email);
      if (problem) return setError(problem);
    }
    setBusy(true);
    try {
      const { data } = await api.put('/me', { ...profilePayload(form), email: form.email.trim(), bio: form.bio.trim(), profilePublic: form.profilePublic });
      setMember(data);
      navigate('/me', { replace: true });
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
    return null;
  };

  return (
    <form onSubmit={save}>
      <h1 className="page-title">프로필 수정</h1>
      <div className="panel">
        <ProfileFields form={form} setForm={setForm} nameLocked />
        <div className="field">
          <div className="between"><label>한마디 (기타 사항)</label><span className="tiny">{form.bio.length}/{BIO_MAX}</span></div>
          <textarea className="textarea" maxLength={BIO_MAX} placeholder="보드게임과 관련된 이야기만 적어 주세요" value={form.bio}
            onChange={(e) => setForm({ ...form, bio: e.target.value })} />
        </div>
        <div className="field">
          <label>이메일</label>
          <input type="email" className="input" maxLength={100} autoCapitalize="none" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
          <EmailTypoHint email={form.email} onFix={(fixed) => setForm({ ...form, email: fixed })} />
          <p className="hint">이메일을 바꾸면 다음 로그인부터 새 이메일로 로그인해요.</p>
        </div>
        <div className="between" style={{ padding: '4px 4px 0' }}>
          <div>
            <b>추가 정보 공개</b>
            <p className="hint" style={{ paddingLeft: 0 }}>끄면 다른 회원에게 좋아하는 게임과 한마디가 보이지 않아요.</p>
          </div>
          <label className="switch">
            <input type="checkbox" checked={form.profilePublic} onChange={(e) => setForm({ ...form, profilePublic: e.target.checked })} />
            <span />
          </label>
        </div>
      </div>
      {error && <p className="error">{error}</p>}
      <button className="btn btn-primary btn-block" style={{ marginTop: 16 }} disabled={busy}>저장</button>
    </form>
  );
}
