import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../../api/client';
import { CATEGORY_COLOR, formatShortDate, roomText, timeRange, todayIso } from '../../utils/format';
import AdminTabs from './AdminTabs';

export default function AdminMeetups() {
  const [list, setList] = useState(null);
  const [error, setError] = useState('');
  const load = useCallback(() => {
    api.get('/admin/meetups').then((r) => setList(r.data)).catch((e) => setError(errorMessage(e)));
  }, []);
  useEffect(load, [load]);

  const act = async (fn, msg) => {
    if (msg && !window.confirm(msg)) return;
    try {
      await fn();
      load();
    } catch (e) {
      alert(errorMessage(e));
    }
  };
  const today = todayIso();

  return (
    <>
      <AdminTabs />
      <p className="muted" style={{ margin: '0 4px 10px' }}>지난 30일 ~ 앞으로 90일의 벙</p>
      {error && <p className="error">{error}</p>}
      {!list && <div className="loading">불러오는 중…</div>}
      <section className="panel" style={{ padding: '4px 14px' }}>
        {list?.length === 0 && <div className="empty">벙이 없어요</div>}
        {list?.map((m) => (
          <div key={m.id} className="list-row" style={{ opacity: m.date < today ? 0.6 : 1 }}>
            <span style={{ width: 6, alignSelf: 'stretch', borderRadius: 3, background: CATEGORY_COLOR[m.category] }} />
            <Link to={`/meetups/${m.id}`} className="grow">
              <b>[{m.categoryLabel}] {m.title}</b>
              <span className="tiny" style={{ display: 'block' }}>
                {formatShortDate(m.date)} {timeRange(m.startTime, m.endTime)} · {roomText(m.room)} · {m.host.name} · {m.participantCount}/{m.capacity}명
                {m.pendingCount > 0 && ` · 대기 ${m.pendingCount}`}
              </span>
            </Link>
            <span className="adm-row-actions">
              {m.date >= today && (
                <button className="btn btn-sm" onClick={() => act(() => api.patch(`/meetups/${m.id}/status`, { status: m.status === 'OPEN' ? 'CLOSED' : 'OPEN' }))}>
                  {m.status === 'OPEN' ? '마감' : '재개'}
                </button>
              )}
              <button className="btn btn-sm btn-danger" onClick={() => act(() => api.delete(`/meetups/${m.id}`), `'${m.title}' 벙을 삭제할까요?`)}>삭제</button>
            </span>
          </div>
        ))}
      </section>
    </>
  );
}
