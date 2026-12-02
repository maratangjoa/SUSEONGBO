import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../../api/client';
import { formatDate, timeRange, todayIso } from '../../utils/format';
import './MyScheduleTab.css';

export default function MyScheduleTab() {
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/me/schedules').then((r) => setItems(r.data)).catch((e) => setError(errorMessage(e)));
  }, []);

  if (error) return <p className="error-text">{error}</p>;
  if (!items) return <div className="loading">불러오는 중…</div>;

  const today = todayIso();
  const upcoming = items.filter((i) => i.date >= today);
  const past = items.filter((i) => i.date < today).reverse();

  const renderItem = (i) => (
    <Link key={`${i.kind}-${i.id}`} to={i.kind === 'MEETUP' ? `/meetups/${i.id}` : `/days/${i.date}`} className="my-item">
      <div className="my-item-top">
        <span className={`badge ${i.kind === 'OFFICIAL' ? 'badge-green' : 'badge-blue'}`}>
          {i.kind === 'OFFICIAL' ? '공식 일정' : '개별 일정'}
        </span>
        {i.hosted && <span className="badge badge-purple">주최</span>}
        {i.pending && <span className="badge badge-orange">승인 대기</span>}
      </div>
      <b className="my-item-title">{i.title}</b>
      <span className="muted">
        {formatDate(i.date)} · {timeRange(i.startTime, i.endTime)}
        {i.location && ` · 📍 ${i.location}`}
      </span>
    </Link>
  );

  return (
    <section>
      <h3 className="section-title">예정된 일정 ({upcoming.length})</h3>
      {upcoming.length ? upcoming.map(renderItem) : <div className="empty">예정된 일정이 없어요.</div>}
      <h3 className="section-title">지난 일정 (최근 90일)</h3>
      {past.length ? past.map(renderItem) : <div className="empty">지난 일정이 없어요.</div>}
    </section>
  );
}
