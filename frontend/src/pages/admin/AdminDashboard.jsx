import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../../api/client';
import Avatar from '../../components/Avatar';
import { formatShortDate, personLabel } from '../../utils/format';
import AdminTabs from './AdminTabs';

export default function AdminDashboard() {
  const [s, setS] = useState(null);
  const [pending, setPending] = useState([]);
  const [error, setError] = useState('');

  const load = useCallback(() => {
    api.get('/admin/summary').then((r) => setS(r.data)).catch((e) => setError(errorMessage(e)));
    api.get('/admin/members', { params: { status: 'PENDING' } }).then((r) => setPending(r.data)).catch(() => {});
  }, []);
  useEffect(load, [load]);

  const decide = async (id, action) => {
    try {
      await api.patch(`/members/${id}/${action}`);
      load();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  return (
    <>
      <AdminTabs />
      {error && <p className="error">{error}</p>}
      {!s ? <div className="loading">불러오는 중…</div> : (
        <>
          <div className="kpis">
            <div className="kpi"><b>{s.activeMembers}</b><span>활동 회원</span></div>
            <div className={`kpi ${s.pendingMembers ? 'alert' : ''}`}><b>{s.pendingMembers}</b><span>가입 대기</span></div>
            <div className="kpi"><b>{s.managers}</b><span>방장·부방장</span></div>
            <div className="kpi"><b>{s.thisMonthParticipations}</b><span>이번 달 참여(건)</span></div>
            <div className="kpi"><b>{s.upcomingOfficials}</b><span>30일 내 공식일정(일)</span></div>
            <div className="kpi"><b>{s.openMeetups}</b><span>모집 중 벙</span></div>
          </div>

          <div className="section-head"><h2>가입 승인 대기 {pending.length}</h2></div>
          <section className="panel" style={{ padding: '4px 14px' }}>
            {pending.length === 0 && <div className="empty">대기 중인 신청이 없어요</div>}
            {pending.map((m) => (
              <div key={m.id} className="list-row">
                <Avatar name={m.name} />
                <span className="grow"><b>{personLabel(m)}</b><span className="tiny" style={{ display: 'block' }}>{m.email} · {m.joinedAt?.slice(0, 10)}</span></span>
                <span className="adm-row-actions">
                  <button className="btn btn-sm btn-primary" onClick={() => decide(m.id, 'approve')}>승인</button>
                  <button className="btn btn-sm btn-danger" onClick={() => window.confirm(`${m.name}님 가입을 거절할까요?`) && decide(m.id, 'reject')}>거절</button>
                </span>
              </div>
            ))}
          </section>

          <div className="section-head"><h2>이번 달 참여 TOP 5</h2></div>
          <section className="panel" style={{ padding: '4px 14px' }}>
            {s.topMembers.length === 0 && <div className="empty">아직 이번 달 참여가 없어요</div>}
            {s.topMembers.map((m, i) => (
              <div key={m.id} className="list-row">
                <b style={{ width: 22, color: i < 3 ? 'var(--accent)' : 'var(--muted)' }}>{i + 1}</b>
                <Avatar name={m.name} size="sm" />
                <span className="grow">{personLabel(m)}</span>
                <b>{m.count}회</b>
              </div>
            ))}
          </section>

          <div className="section-head"><h2>장기 미참여 (30일+) {s.inactiveMembers.length}</h2><Link to="/admin/members">회원 관리</Link></div>
          <section className="panel" style={{ padding: '4px 14px' }}>
            {s.inactiveMembers.length === 0 && <div className="empty">모두 꾸준히 참여 중이에요</div>}
            {s.inactiveMembers.map((m) => (
              <div key={m.id} className="list-row">
                <Avatar name={m.name} size="sm" />
                <span className="grow">{personLabel(m)}</span>
                <span className="tiny">{m.lastParticipationDate ? `${formatShortDate(m.lastParticipationDate)} · ${m.daysSince}일 전` : '참여 기록 없음'}</span>
              </div>
            ))}
          </section>
        </>
      )}
    </>
  );
}
