import { useCallback, useEffect, useState } from 'react';
import api, { errorMessage } from '../../api/client';
import { useAuth } from '../../auth/AuthContext';
import GameChips from '../../components/GameChips';
import ProfileViewModal from '../../components/ProfileViewModal';
import { ROLE_LABEL, ageOf, formatShortDate, gameLabel, personLabel } from '../../utils/format';
import './MembersTab.css';

/** 인원 명단 + (방장·운영진) 가입 승인 + (방장) 강퇴·운영진 지정 */
export default function MembersTab() {
  const { member: me, isManager, isOwner } = useAuth();
  const [members, setMembers] = useState(null);
  const [pending, setPending] = useState([]);
  const [keyword, setKeyword] = useState('');
  const [error, setError] = useState('');
  const [profileId, setProfileId] = useState(null);

  const load = useCallback(() => {
    api.get('/members').then((r) => setMembers(r.data)).catch((e) => setError(errorMessage(e)));
    if (isManager) api.get('/members/pending').then((r) => setPending(r.data)).catch(() => {});
  }, [isManager]);

  useEffect(load, [load]);

  const act = async (url, confirmMsg, body) => {
    if (confirmMsg && !window.confirm(confirmMsg)) return;
    try {
      const { data } = await api.patch(url, body);
      alert(data.message);
      load();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const filtered = (members || []).filter((m) => m.name.includes(keyword.trim()));

  return (
    <section>
      {isManager && pending.length > 0 && (
        <div className="card pending-card">
          <h3 className="section-title" style={{ marginTop: 0 }}>🕒 가입 승인 대기 ({pending.length})</h3>
          {pending.map((p) => (
            <div key={p.id} className="pending-row">
              <div>
                <b>{personLabel(p)}</b>
                <p className="muted" style={{ margin: '2px 0 0' }}>{p.email} · 선호: {p.preferredGames.map(gameLabel).join(', ') || '-'}</p>
              </div>
              <div className="pending-actions">
                <button className="btn btn-small btn-green" onClick={() => act(`/members/${p.id}/approve`)}>승인</button>
                <button className="btn btn-small btn-danger" onClick={() => act(`/members/${p.id}/reject`, `${p.name}님의 가입을 거절할까요?`)}>거절</button>
              </div>
            </div>
          ))}
        </div>
      )}

      <div className="list-head" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <h3 className="section-title" style={{ margin: 0 }}>👥 인원 명단 ({members?.length ?? 0})</h3>
      </div>
      <input className="input" placeholder="이름 검색" value={keyword} onChange={(e) => setKeyword(e.target.value)}
        style={{ margin: '10px 0 12px' }} />

      {error && <p className="error-text">{error}</p>}
      {!members && !error && <div className="loading">불러오는 중…</div>}

      {filtered.map((m) => (
        <div key={m.id} className="member-row">
          <div className="member-main">
            <div className="member-name">
              <b>{personLabel(m)}</b>
              <span className="muted">({ageOf(m.birthYear)}세)</span>
              {m.role !== 'MEMBER' && (
                <span className={`badge ${m.role === 'OWNER' ? 'badge-purple' : 'badge-blue'}`}>{ROLE_LABEL[m.role]}</span>
              )}
            </div>
            {m.preferredGames.length > 0 && (
              <div className="member-games"><GameChips codes={m.preferredGames} small /></div>
            )}
            {!m.profilePublic && m.id !== me.id && <p className="member-stats">🔒 추가 정보 비공개</p>}
            <p className="member-stats">
              마지막 참여 {m.lastParticipationDate ? formatShortDate(m.lastParticipationDate) : '-'} · 이달 {m.thisMonthCount}회
            </p>
          </div>
          <div className="member-actions">
            <button className="btn btn-small" onClick={() => setProfileId(m.id)}>프로필 보기</button>
            {isOwner && (
              <button className="btn btn-small" onClick={() => {
                const name = window.prompt(`${m.name}님의 새 이름 (중복 불가, 예: 유진A)`, m.name);
                if (name && name.trim() && name.trim() !== m.name) act(`/members/${m.id}/name`, null, { name: name.trim() });
              }}>이름 변경</button>
            )}
            {isOwner && m.id !== me.id && m.role !== 'OWNER' && (
              <>
                <button className="btn btn-small" onClick={() =>
                  act(`/members/${m.id}/role`, null, { role: m.role === 'MANAGER' ? 'MEMBER' : 'MANAGER' })}>
                  {m.role === 'MANAGER' ? '운영진 해제' : '운영진 지정'}
                </button>
                <button className="btn btn-small btn-danger" onClick={() =>
                  act(`/members/${m.id}/ban`, `${m.name}님을 강퇴할까요?\n예정된 참여가 모두 취소되고 로그인할 수 없게 됩니다.`)}>
                  강퇴
                </button>
              </>
            )}
          </div>
        </div>
      ))}
      {profileId && <ProfileViewModal memberId={profileId} onClose={() => setProfileId(null)} />}
    </section>
  );
}
