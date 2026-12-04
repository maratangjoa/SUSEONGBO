import { useEffect, useState } from 'react';
import api, { errorMessage } from '../api/client';
import Avatar from '../components/Avatar';
import GameChips from '../components/GameChips';
import ProfileSheet from '../components/ProfileSheet';
import { ROLE_LABEL, formatShortDate, personLabel } from '../utils/format';
import { LIMIT } from '../utils/limits';

/** 회원 명단 (모든 회원이 볼 수 있음) */
export default function MembersPage() {
  const [list, setList] = useState(null);
  const [q, setQ] = useState('');
  const [error, setError] = useState('');
  const [profileId, setProfileId] = useState(null);

  useEffect(() => {
    api.get('/members').then((r) => setList(r.data)).catch((e) => setError(errorMessage(e)));
  }, []);

  const shown = (list || []).filter((m) => m.name.includes(q.trim()));
  return (
    <>
      <h1 className="page-title">회원 명단 {list && <span className="muted">{list.length}명</span>}</h1>
      <input className="input" placeholder="이름으로 찾기" maxLength={LIMIT.search} value={q} onChange={(e) => setQ(e.target.value)} style={{ marginBottom: 12 }} />
      {error && <p className="error">{error}</p>}
      {!list && !error && <div className="loading">불러오는 중…</div>}
      <section className="panel" style={{ padding: '4px 14px' }}>
        {shown.map((m) => (
          <button key={m.id} className="list-row" onClick={() => setProfileId(m.id)}>
            <Avatar name={m.name} />
            <span className="grow">
              <span className="row" style={{ gap: 6 }}>
                <b>{personLabel(m)}</b>
                {m.role !== 'MEMBER' && <span className="tag water">{ROLE_LABEL[m.role]}</span>}
              </span>
              {m.preferredGames.length > 0 && <div style={{ marginTop: 4 }}><GameChips codes={m.preferredGames} small /></div>}
              <span className="tiny">마지막 참여 {m.lastParticipationDate ? formatShortDate(m.lastParticipationDate) : '-'} · 이번 달 {m.thisMonthCount}회</span>
            </span>
          </button>
        ))}
        {list && shown.length === 0 && <div className="empty">찾는 회원이 없어요</div>}
      </section>
      {profileId && <ProfileSheet memberId={profileId} onClose={() => setProfileId(null)} />}
    </>
  );
}
