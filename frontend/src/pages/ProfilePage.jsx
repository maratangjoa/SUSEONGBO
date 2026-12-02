import { useEffect, useState } from 'react';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import GameChips from '../components/GameChips';
import ProfileEditModal from '../components/ProfileEditModal';
import { ROLE_LABEL, ageOf, formatDate, personLabel } from '../utils/format';
import './ProfilePage.css';

export default function ProfilePage() {
  const { member, setMember, logout } = useAuth();
  const [stats, setStats] = useState(null);
  const [pw, setPw] = useState({ currentPassword: '', newPassword: '', confirm: '' });
  const [msg, setMsg] = useState({ profile: '', pw: '', error: '' });
  const [editing, setEditing] = useState(false);

  useEffect(() => {
    api.get('/me/stats').then((r) => setStats(r.data)).catch(() => {});
  }, []);


  const changePw = async () => {
    if (pw.newPassword.length < 8) return setMsg({ ...msg, error: '새 비밀번호는 8자 이상입니다.' });
    if (pw.newPassword !== pw.confirm) return setMsg({ ...msg, error: '새 비밀번호가 서로 다릅니다.' });
    try {
      await api.put('/me/password', { currentPassword: pw.currentPassword, newPassword: pw.newPassword });
      setPw({ currentPassword: '', newPassword: '', confirm: '' });
      setMsg({ profile: '', pw: '비밀번호를 변경했습니다.', error: '' });
    } catch (e) {
      setMsg({ ...msg, error: errorMessage(e) });
    }
  };

  const maxCount = Math.max(1, ...(stats?.recentMonths.map((m) => m.count) || [1]));

  return (
    <div className="page">
      <h1 className="page-title">🙂 내 정보</h1>

      <div className="card profile-head">
        <div>
          <b className="profile-name">{personLabel(member)}</b>
          <span className="badge badge-purple" style={{ marginLeft: 6 }}>{ROLE_LABEL[member.role]}</span>
          <p className="muted" style={{ margin: '6px 0 0' }}>
            {ageOf(member.birthYear)}세 · 아이디 {member.loginId}
          </p>
        </div>
      </div>

      <div className="card">
        <h3 className="section-title" style={{ marginTop: 0 }}>📈 참여 통계</h3>
        <div className="stat-grid">
          <div className="stat-box">
            <span className="muted">마지막 참여</span>
            <b>{stats?.lastParticipationDate ? formatDate(stats.lastParticipationDate) : '기록 없음'}</b>
          </div>
          <div className="stat-box">
            <span className="muted">이번 달 참여</span>
            <b className="stat-big">{stats?.thisMonthCount ?? '-'}회</b>
          </div>
        </div>
        <p className="muted" style={{ margin: '16px 0 8px' }}>최근 3개월</p>
        <div className="month-bars">
          {stats?.recentMonths.map((m) => (
            <div key={m.month} className="month-bar">
              <span className="month-count">{m.count}</span>
              <div className="month-fill" style={{ height: `${(m.count / maxCount) * 90 + 4}px` }} />
              <span className="month-label">{Number(m.month.slice(5))}월</span>
            </div>
          ))}
        </div>
      </div>

      <div className="card">
        <h3 className="section-title" style={{ marginTop: 0 }}>
          프로필
          <button className="btn btn-small" onClick={() => setEditing(true)}>프로필 수정</button>
        </h3>
        <span className="label" style={{ display: 'block', fontSize: 13, color: 'var(--sub)', marginBottom: 6 }}>선호 게임 종류</span>
        {member.preferredGames.length ? <GameChips codes={member.preferredGames} small /> : <p className="muted">-</p>}
        <span className="label" style={{ display: 'block', fontSize: 13, color: 'var(--sub)', margin: '14px 0 6px' }}>기타 사항</span>
        <p style={{ margin: 0, whiteSpace: 'pre-wrap' }}>{member.bio || '-'}</p>
        <p className="muted" style={{ margin: '14px 0 0' }}>
          {member.profilePublic ? '🌐 추가 정보 공개 중' : '🔒 추가 정보 비공개'} · 이메일 {member.email}
        </p>
        {msg.profile && <p className="ok-text">{msg.profile}</p>}
      </div>

      <div className="card">
        <h3 className="section-title" style={{ marginTop: 0 }}>비밀번호 변경</h3>
        <div className="field">
          <input type="password" className="input" placeholder="현재 비밀번호" autoComplete="current-password"
            value={pw.currentPassword} onChange={(e) => setPw({ ...pw, currentPassword: e.target.value })} />
        </div>
        <div className="field">
          <input type="password" className="input" placeholder="새 비밀번호 (8자 이상)" autoComplete="new-password"
            value={pw.newPassword} onChange={(e) => setPw({ ...pw, newPassword: e.target.value })} />
        </div>
        <div className="field">
          <input type="password" className="input" placeholder="새 비밀번호 확인" autoComplete="new-password"
            value={pw.confirm} onChange={(e) => setPw({ ...pw, confirm: e.target.value })} />
        </div>
        <button className="btn btn-block" onClick={changePw} disabled={!pw.currentPassword || !pw.newPassword}>변경</button>
        {msg.pw && <p className="ok-text">{msg.pw}</p>}
      </div>

      {msg.error && <p className="error-text">{msg.error}</p>}
      <button className="btn btn-danger btn-block" onClick={logout}>로그아웃</button>

      {editing && (
        <ProfileEditModal member={member} onClose={() => setEditing(false)}
          onSaved={(data) => { setMember(data); setMsg({ profile: '저장했습니다.', pw: '', error: '' }); }} />
      )}
    </div>
  );
}
