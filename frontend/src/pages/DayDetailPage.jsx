import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import MeetupCard from '../components/MeetupCard';
import OfficialFormModal from '../components/OfficialFormModal';
import OfficialJoinModal from '../components/OfficialJoinModal';
import TimelineModal from '../components/TimelineModal';
import { formatDate, timeRange } from '../utils/format';

export default function DayDetailPage() {
  const { date } = useParams();
  const navigate = useNavigate();
  const { isManager } = useAuth();
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [modal, setModal] = useState(null);

  const load = useCallback(() => {
    api.get(`/calendar/${date}`).then((r) => setData(r.data)).catch((e) => setError(errorMessage(e)));
  }, [date]);

  useEffect(load, [load]);

  if (error) return <div className="page"><p className="error-text">{error}</p></div>;
  if (!data) return <div className="loading">불러오는 중…</div>;
  const o = data.official;

  return (
    <div className="page">
      <button className="back-link" onClick={() => navigate(-1)}>‹ 뒤로</button>
      <h1 className="page-title">{formatDate(date)}</h1>

      <div className="btn-row" style={{ marginBottom: 14 }}>
        <button className="btn" onClick={() => setModal('timeline')}>📊 전체 현황</button>
        <Link className="btn" to={`/meetups/new?date=${date}`}>+ 개별 일정</Link>
      </div>

      <h3 className="section-title">공식 일정</h3>
      {o ? (
        <div className="card" style={{ border: '2px solid var(--green-line)' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <b style={{ fontSize: 17 }}>{o.title}</b>
            <span className="badge badge-green">참여 {o.participantCount}명</span>
          </div>
          <p className="muted">운영 {timeRange(o.startTime, o.endTime)}{o.location && ` · 📍 ${o.location}`}</p>
          {o.memo && <p style={{ whiteSpace: 'pre-wrap', fontSize: 14 }}>{o.memo}</p>}
          {o.myParticipation && (
            <p className="ok-text">✓ 내 참여: {timeRange(o.myParticipation.startTime, o.myParticipation.endTime)}
              {o.myParticipation.guests.length > 0 && ` (게스트 ${o.myParticipation.guests.length}명)`}</p>
          )}
          <div className="btn-row">
            <button className="btn btn-green" onClick={() => setModal('join')}>
              {o.myParticipation ? '참여 시간 수정' : '공식 일정 참여'}
            </button>
            {isManager && <button className="btn" onClick={() => setModal('edit')}>일정 수정</button>}
          </div>
        </div>
      ) : (
        <div className="card">
          <p className="muted" style={{ margin: 0 }}>이 날짜에는 공식 일정이 없어요.</p>
          {isManager && (
            <button className="btn btn-green btn-block" style={{ marginTop: 12 }} onClick={() => setModal('create')}>
              공식 일정 등록
            </button>
          )}
        </div>
      )}

      <h3 className="section-title">개별 일정 ({data.meetups.length})</h3>
      {data.meetups.length === 0 && <div className="empty">이 날짜의 개별 일정이 없어요.</div>}
      {data.meetups.map((m) => <MeetupCard key={m.id} meetup={m} onChanged={load} />)}

      {modal === 'timeline' && <TimelineModal date={date} onClose={() => setModal(null)} />}
      {modal === 'join' && <OfficialJoinModal official={o} onClose={() => setModal(null)} onSaved={load} />}
      {(modal === 'edit' || modal === 'create') && (
        <OfficialFormModal date={date} official={modal === 'edit' ? o : null} onClose={() => setModal(null)} onSaved={load} />
      )}
    </div>
  );
}
