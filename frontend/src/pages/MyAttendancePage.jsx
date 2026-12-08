import { useEffect, useState } from 'react';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { daysUntil, deadlineTone, formatShortDate } from '../utils/format';

/** 내 출석 기록 + 휴면 기한 */
export default function MyAttendancePage() {
  const { member } = useAuth();
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => {
    api.get('/me/attendances').then((r) => setItems(r.data)).catch((e) => setError(errorMessage(e)));
  }, []);

  const left = member.dormancyDeadline ? daysUntil(member.dormancyDeadline) : null;

  return (
    <>
      <h1 className="page-title">출석 기록</h1>
      <section className="panel" style={{ padding: 14, marginBottom: 12 }}>
        {left === null ? (
          <p className="tiny">방장·부방장은 출석 기한이 없어요.</p>
        ) : (
          <>
            <span className={`tag ${deadlineTone(left)}`}>휴면까지 D-{Math.max(0, left)}</span>
            <p className="tiny" style={{ marginTop: 6 }}>
              {formatShortDate(member.dormancyDeadline)}까지 벙이나 공식일정에 한 번 참석하면 기한이 30일 늘어나요.
              (시작 2시간 뒤 자동 출석)
            </p>
          </>
        )}
      </section>
      {error && <p className="error">{error}</p>}
      {!items && !error && <div className="loading">불러오는 중…</div>}
      <section className="panel">
        {items && items.length === 0 && <div className="empty">아직 출석 기록이 없어요</div>}
        {items && items.map((a) => (
          <div key={a.id} className="list-row">
            <span className="grow">
              <b style={a.canceled ? { textDecoration: 'line-through', color: 'var(--muted)' } : undefined}>{a.title}</b>
              <span className="tiny" style={{ display: 'block' }}>
                {formatShortDate(a.date)} · {a.type === 'MEETUP' ? '벙' : '공식일정'}
              </span>
            </span>
            {a.canceled && <span className="tag danger">노쇼 처리</span>}
          </div>
        ))}
      </section>
    </>
  );
}
