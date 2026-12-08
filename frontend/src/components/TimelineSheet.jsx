import { useEffect, useMemo, useState } from 'react';
import api, { errorMessage } from '../api/client';
import { formatDate, formatTime, personLabel, toMinutes } from '../utils/format';
import Sheet from './Sheet';
import './TimelineSheet.css';
import AttendanceReport from './AttendanceReport';

const FILTERS = [
  { key: 'ALL', label: '전체' },
  { key: 'OFFICIAL', label: '공식일정' },
  { key: 'MEETUP', label: '벙' },
];

const endMin = (t) => (t.startsWith('23:59') ? 24 * 60 : toMinutes(t));

/**
 * 시간표: 위에는 시간대별 인원(진할수록 많음), 아래는 사람별 막대.
 * 화면 폭에 맞춰 줄여 그려서 옆으로 밀 필요가 없음.
 */
export default function TimelineSheet({ date, onClose }) {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [filter, setFilter] = useState('ALL');

  useEffect(() => {
    api.get(`/calendar/${date}/timeline`).then((r) => setData(r.data)).catch((e) => setError(errorMessage(e)));
  }, [date]);

  const rows = useMemo(() => (data ? data.rows
    .map((r) => ({ ...r, bars: filter === 'ALL' ? r.bars : r.bars.filter((b) => b.kind === filter) }))
    .filter((r) => r.bars.length) : []), [data, filter]);

  if (!data) {
    return <Sheet title="시간표" onClose={onClose}>{error ? <p className="error">{error}</p> : <div className="loading">불러오는 중…</div>}</Sheet>;
  }

  const from = data.startHour * 60;
  const span = (data.endHour - data.startHour) * 60;
  const pos = (min) => `${((min - from) / span) * 100}%`;
  const hours = Array.from({ length: data.endHour - data.startHour }, (_, i) => data.startHour + i);
  const heat = hours.map((h) => rows.filter((r) => r.bars.some((b) =>
    toMinutes(b.start) < (h + 1) * 60 && endMin(b.end) > h * 60)).length);
  const peak = Math.max(1, ...heat);

  return (
    <Sheet title="시간표" onClose={onClose} tall>
      <p className="muted" style={{ marginBottom: 12 }}>{formatDate(date)} · {rows.length}명</p>
      <div className="segment">
        {FILTERS.map((f) => (
          <button key={f.key} className={filter === f.key ? 'on' : ''} onClick={() => setFilter(f.key)}>{f.label}</button>
        ))}
      </div>

      {rows.length === 0 ? <div className="empty">아직 아무도 없어요</div> : (
        <>
          <p className="tl-cap">시간대별 인원</p>
          <div className="tl-heat">
            {hours.map((h, i) => (
              <div key={h} className="tl-heat-cell" style={{ background: `rgba(47,58,143,${0.12 + (heat[i] / peak) * 0.88})` }}>
                <b>{heat[i] || ''}</b>
                <small>{h}</small>
              </div>
            ))}
          </div>

          <p className="tl-cap">사람별 (회원 가나다순, 게스트는 초대한 회원 아래)</p>
          <div className="tl-list">
            {rows.map((r, i) => (
              <div key={i} className={`tl-row ${r.guest ? 'guest' : ''}`}>
                <div className="tl-who">
                  <b>{r.guest ? `└ ${personLabel(r)}` : personLabel(r)}</b>
                  <small>{r.bars.map((b) => `${formatTime(b.start)}-${formatTime(b.end)}`).join(', ')}</small>
                </div>
                <div className="tl-track">
                  {r.bars.map((b, j) => (
                    <span key={j} className={`tl-bar ${b.kind === 'MEETUP' ? 'meetup' : ''}`}
                      style={{ left: pos(toMinutes(b.start)), width: `calc(${pos(endMin(b.end))} - ${pos(toMinutes(b.start))})` }}
                      title={b.title} />
                  ))}
                </div>
              </div>
            ))}
          </div>
          <p className="tiny" style={{ marginTop: 10 }}>남색 = 공식일정 · 노랑 = 벙</p>
        </>
      )}
      <AttendanceReport type="OFFICIAL" refKey={date} />
    </Sheet>
  );
}
