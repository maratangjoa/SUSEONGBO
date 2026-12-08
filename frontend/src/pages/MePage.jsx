import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { clearSavedEmail, clearTokens } from '../auth/tokenStore';
import { LIMIT } from '../utils/limits';
import { openTutorial } from '../components/Tutorial';
import Avatar from '../components/Avatar';
import ContactInfo from '../components/ContactInfo';
import GameChips from '../components/GameChips';
import Icon from '../components/Icon';
import Sheet from '../components/Sheet';
import useInstall from '../hooks/useInstall';
import { ROLE_LABEL, ageOf, daysUntil, deadlineTone, formatShortDate, personLabel } from '../utils/format';
import './MePage.css';

export default function MePage() {
  const { member, isManager, logout, setMember } = useAuth();
  const install = useInstall();
  const navigate = useNavigate();
  const [stats, setStats] = useState(null);
  const [sheet, setSheet] = useState(null);
  const [savingPublic, setSavingPublic] = useState(false);
  // 추가 정보 공개 ON/OFF: 바로 저장 (나머지 값은 그대로 보냄)
  const togglePublic = async () => {
    setSavingPublic(true);
    try {
      const { data } = await api.put('/me', {
        birthYear: member.birthYear % 100, gender: member.gender, preferredGames: member.preferredGames,
        email: member.email, bio: member.bio || '', profilePublic: !member.profilePublic,
      });
      setMember(data);
    } catch (e) {
      alert(errorMessage(e));
    } finally {
      setSavingPublic(false);
    }
  };
  // 마지막으로 본 탭 기억 (메뉴에서 들어갔다가 돌아와도 같은 탭)
  const [tab, setTab] = useState(() => sessionStorage.getItem('meTab') || 'activity');
  const pickTab = (key) => {
    setTab(key);
    sessionStorage.setItem('meTab', key);
  };

  useEffect(() => {
    api.get('/me/stats').then((r) => setStats(r.data)).catch(() => {});
  }, []);

  const left = member.dormancyDeadline ? daysUntil(member.dormancyDeadline) : null;
  const max = Math.max(1, ...(stats?.recentMonths.map((m) => m.count) || [1]));
  // 내 정보 메뉴: 탭별로 묶기 (to = 화면 이동, action = 창 열기)
  const MENU_TABS = [
    { key: 'activity', label: '활동', items: [
      { to: '/me/schedules', icon: 'calendar', label: '나의 일정' },
      { to: '/me/attendance', icon: 'check', label: '출석 기록' },
      { to: '/members', icon: 'users', label: '회원 명단' },
    ] },
    { key: 'games', label: '보드게임', items: [
      { to: '/me/games', icon: 'dice', label: '보유 보드게임' },
      { to: '/me/notes', icon: 'doc', label: '게임 메모' },
    ] },
    { key: 'settings', label: '설정', items: [
      { to: '/me/edit', icon: 'edit', label: '프로필 수정' },
      { to: '/notifications/settings', icon: 'bell', label: '알림 설정' },
      { action: () => setSheet('pw'), icon: 'key', label: '비밀번호 변경' },
      install.canPrompt && { action: install.prompt, icon: 'download', label: '앱으로 설치하기' },
    ] },
    { key: 'help', label: '도움말', items: [
      { to: '/notices', icon: 'megaphone', label: '공지 · 모임 규칙 · 가이드' },
      { action: openTutorial, icon: 'doc', label: '사용법 보기 (튜토리얼)' },
      { action: () => setSheet('contact'), icon: 'megaphone', label: '문의하기 & 버그 제보' },
    ] },
  ];
  const current = MENU_TABS.find((t) => t.key === tab) || MENU_TABS[0];

  return (
    <>
      {/* 프로필 머리: 가운데 큰 아바타 + 수정 연필, 이름, 이메일 */}
      <section className="me-hero">
        <Link to="/me/edit" className="me-avatar" aria-label="프로필 수정">
          <Avatar name={member.name} size="xl" />
          <span className="me-avatar-edit"><Icon name="edit" size={16} /></span>
        </Link>
        <h1 className="me-name">{personLabel(member)}</h1>
        <p className="me-email">{member.email}</p>
        <span className="me-role">{ageOf(member.birthYear)}세 · {ROLE_LABEL[member.role]}</span>
      </section>

      {left !== null && left <= 14 && (
        <Link to="/me/attendance" className={`panel dormancy-banner ${deadlineTone(left)}`}>
          <b>{left <= 0 ? '오늘이 출석 기한 마지막 날이에요' : `휴면까지 ${left}일 남았어요`}</b>
          <span className="tiny">{formatShortDate(member.dormancyDeadline)}까지 벙·공식일정에 참석하지 않으면 휴면 계정으로 바뀌어요.</span>
        </Link>
      )}

      {/* 내 프로필: 색 머리 + 항목마다 오른쪽 작은 버튼 */}
      <section className="me-sec">
        <Link to="/me/edit" className="me-sec-head">내 프로필<Icon name="right" size={20} /></Link>
        <div className="me-sec-body">
          <div className="me-row">
            <Icon name="user" /><span className="me-row-val">{member.name}</span>
            <button className="me-row-btn" onClick={() => setSheet('contact')}>변경 요청</button>
          </div>
          <div className="me-row">
            <Icon name="calendar" /><span className="me-row-val">{member.birthYear}년생 · {member.gender === 'F' ? '여' : '남'}</span>
            <Link to="/me/edit" className="me-row-btn">수정</Link>
          </div>
          <div className="me-row">
            <Icon name="mail" /><span className="me-row-val ellipsis">{member.email}</span>
            <Link to="/me/edit" className="me-row-btn">수정</Link>
          </div>
          <div className="me-row top">
            <Icon name="dice" />
            <span className="me-row-val">
              {member.preferredGames.length > 0 ? <GameChips codes={member.preferredGames} small /> : <span className="muted">좋아하는 장르 없음</span>}
            </span>
            <Link to="/me/edit" className="me-row-btn">수정</Link>
          </div>
          <div className="me-row">
            <Icon name="doc" /><span className="me-row-val">{member.bio ? `“${member.bio}”` : <span className="muted">소개 없음</span>}</span>
            <Link to="/me/edit" className="me-row-btn">수정</Link>
          </div>
          <label className="me-toggle">
            <span>추가 정보 공개<small>나이·성별·장르·소개·보유 게임을 회원 명단에 보여줘요</small></span>
            <button type="button" role="switch" aria-checked={member.profilePublic}
              className={`switch ${member.profilePublic ? 'on' : ''}`} onClick={togglePublic} disabled={savingPublic}>
              <i />{member.profilePublic ? 'ON' : 'OFF'}
            </button>
          </label>
          {member.role !== 'OWNER' && (
            <div className="me-row sep">
              <Icon name="logout" /><span className="me-row-val">회원 탈퇴</span>
              <button className="me-row-btn" onClick={() => setSheet('withdraw')}>탈퇴하기</button>
            </div>
          )}
        </div>
      </section>

      {/* 내 활동: 같은 모양의 색 머리 카드 */}
      <section className="me-sec">
        <Link to="/me/attendance" className="me-sec-head">내 활동<Icon name="right" size={20} /></Link>
        <div className="me-sec-body me-stats">
          <div className="me-nums">
            <div><b>{stats?.thisMonthCount ?? '-'}</b><span>이번 달 참여</span></div>
            <div><b>{stats?.lastParticipationDate ? formatShortDate(stats.lastParticipationDate) : '-'}</b><span>마지막 참여</span></div>
          </div>
          <div className="me-bars">
            {stats?.recentMonths.map((m) => (
              <div key={m.month} className="me-bar">
                <div className="me-bar-track"><span style={{ height: `${(m.count / max) * 100}%` }}><em>{m.count}</em></span></div>
                <small>{Number(m.month.slice(5))}월</small>
              </div>
            ))}
          </div>
          <p className="tiny" style={{ textAlign: 'center' }}>최근 3개월 참여 횟수</p>
        </div>
      </section>

      {isManager && (
        <section className="panel menu">
          <Link to="/admin" className="list-row admin-row"><Icon name="shield" /><span className="grow title">관리자 페이지</span><Icon name="right" size={18} /></Link>
        </section>
      )}

      <div className="segment me-tabs" role="tablist">
        {MENU_TABS.map((t) => (
          <button key={t.key} role="tab" aria-selected={current.key === t.key}
            className={current.key === t.key ? 'on' : ''} onClick={() => pickTab(t.key)}>{t.label}</button>
        ))}
      </div>
      <section className="panel menu">
        {current.items.filter(Boolean).map((m) => (m.to ? (
          <Link key={m.label} to={m.to} className="list-row"><Icon name={m.icon} /><span className="grow title">{m.label}</span><Icon name="right" size={18} /></Link>
        ) : (
          <button key={m.label} className="list-row" onClick={m.action}><Icon name={m.icon} /><span className="grow title">{m.label}</span><Icon name="right" size={18} /></button>
        )))}
      </section>

      <section className="panel menu">
        <button className="list-row" onClick={async () => { await logout(); navigate('/login'); }}><Icon name="logout" /><span className="grow title">로그아웃</span></button>
      </section>

      <p className="tiny" style={{ textAlign: 'center', marginTop: 8 }}>© 2026 수성보 · 수원 성인 보드게임</p>

      {sheet === 'contact' && <Sheet title="문의하기 & 버그 제보" onClose={() => setSheet(null)}><ContactInfo /></Sheet>}
      {sheet === 'pw' && <PasswordSheet onClose={() => setSheet(null)} />}
      {sheet === 'withdraw' && (
        <WithdrawSheet onClose={() => setSheet(null)} onDone={() => { clearTokens(); clearSavedEmail(); setMember(null); navigate('/login', { replace: true }); }} />
      )}
    </>
  );
}

function PasswordSheet({ onClose }) {
  const [f, setF] = useState({ currentPassword: '', newPassword: '', confirm: '' });
  const [msg, setMsg] = useState('');
  const [error, setError] = useState('');
  const save = async () => {
    setError('');
    if (f.newPassword.length < 8) return setError('새 비밀번호는 8자 이상이에요.');
    if (f.newPassword !== f.confirm) return setError('새 비밀번호가 서로 달라요.');
    try {
      await api.put('/me/password', { currentPassword: f.currentPassword, newPassword: f.newPassword });
      setMsg('비밀번호를 바꿨어요. 다른 기기는 로그아웃돼요.');
      setF({ currentPassword: '', newPassword: '', confirm: '' });
    } catch (e) {
      setError(errorMessage(e));
    }
    return null;
  };
  return (
    <Sheet title="비밀번호 변경" onClose={onClose}
      footer={<button className="btn btn-primary" onClick={save} disabled={!f.currentPassword || !f.newPassword}>변경</button>}>
      {['currentPassword', 'newPassword', 'confirm'].map((k, i) => (
        <div className="field" key={k}>
          <label>{['현재 비밀번호', '새 비밀번호 (8자 이상)', '새 비밀번호 확인'][i]}</label>
          <input type="password" className="input" maxLength={LIMIT.password} value={f[k]} autoComplete={i ? 'new-password' : 'current-password'}
            onChange={(e) => setF({ ...f, [k]: e.target.value })} />
        </div>
      ))}
      {msg && <p className="success">{msg}</p>}
      {error && <p className="error">{error}</p>}
    </Sheet>
  );
}

function WithdrawSheet({ onClose, onDone }) {
  const [password, setPassword] = useState('');
  const [agree, setAgree] = useState(false);
  const [error, setError] = useState('');
  const submit = async () => {
    try {
      const { data } = await api.delete('/me', { data: { password } });
      alert(data.message);
      onDone();
    } catch (e) {
      setError(errorMessage(e));
    }
  };
  return (
    <Sheet title="회원 탈퇴" onClose={onClose}
      footer={<><button className="btn" onClick={onClose}>취소</button>
        <button className="btn btn-danger" onClick={submit} disabled={!agree || !password}>탈퇴하기</button></>}>
      <ul className="withdraw-list">
        <li>앞으로 예정된 참여·신청이 모두 취소돼요.</li>
        <li>내가 주최한 예정 벙은 취소돼요.</li>
        <li>회원 정보는 삭제되고, 이름·이메일·성별·나이·탈퇴일만 기록으로 남아요.</li>
        <li><b>30일 동안은 같은 이메일로 다시 가입할 수 없어요.</b> 피치 못할 사정이 있으면 내 정보 → '문의하기 & 버그 제보'로 연락해 주세요.</li>
        <li>다시 가입하면 방장 승인이 다시 필요해요.</li>
      </ul>
      <div className="field"><label>비밀번호 확인</label>
        <input type="password" className="input" maxLength={LIMIT.password} value={password} onChange={(e) => setPassword(e.target.value)} /></div>
      <label className="check"><input type="checkbox" checked={agree} onChange={(e) => setAgree(e.target.checked)} />위 내용을 확인했어요</label>
      {error && <p className="error">{error}</p>}
    </Sheet>
  );
}
