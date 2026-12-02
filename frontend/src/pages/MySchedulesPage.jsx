import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { dateParts, roomText, timeRange, todayIso } from '../utils/format';
import './MySchedulesPage.css';

export default function MySchedulesPage() {
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => {
    api.get('/me/schedules').then((r) => setItems(r.data)).catch((e) => setError(errorMessage(e)));
  }, []);
  if (error) return <p className="error">{error}</p>;
  if (!items) return <div className="loading">불러오는 중…</div>;

  const today = todayIso();
  const groups = [['다가오는 일정', items.filter((i) => i.date >= today)], ['지난 일정 (최근 90일)', items.filter((i) => i.date < today).reverse()]];

  return (
    <>
      <h1 className="page-title">나의 일정</h1>
      {groups.map(([title, list]) => (
        <section key={title}>
          <div className="section-head"><h2>{title}</h2><span className="tiny">{list.length}개</span></div>
          {list.length === 0 ? <div className="panel empty">없어요</div> : (
            <div className="timeline">
              {list.map((i) => {
                const p = dateParts(i.date);
                return (
                  <Link key={`${i.kind}${i.id}${i.date}`} className="tl-item" to={i.kind === 'MEETUP' ? `/meetups/${i.id}` : `/calendar?date=${i.date}`}>
                    <span className={`tl-dot ${i.kind === 'OFFICIAL' ? 'o' : 'm'}`} />
                    <span className="tl-when">{p.m}/{p.d}<small>{p.w}</small></span>
                    <span className="tl-what">
                      <b>{i.title}</b>
                      <small>{timeRange(i.startTime, i.endTime)}{` · ${roomText(i.room)}`}</small>
                    </span>
                    {i.pending && <span className="tag accent">대기</span>}
                    {i.hosted && <span className="tag water">주최</span>}
                  </Link>
                );
              })}
            </div>
          )}
        </section>
      ))}
    </>
  );
}
