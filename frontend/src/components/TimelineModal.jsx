import { useEffect, useMemo, useState } from 'react';
import api, { errorMessage } from '../api/client';
import { formatDate, formatTime, personLabel, toMinutes } from '../utils/format';
import Modal from './Modal';
import './TimelineModal.css';

const TABS = [
  { key: 'ALL', label: '전체' },
  { key: 'OFFICIAL', label: '공식 일정' },
  { key: 'MEETUP', label: '개별 일정' },
];
const COL = 48; // 1시간 칸 너비(px)

/** 참여 현황: 세로=참여자, 가로=시간 막대그래프 */
export default function TimelineModal({ date, onClose, initialTab = 'ALL' }) {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [tab, setTab] = useState(initialTab);

  useEffect(() => {
    api.get(`/calendar/${date}/timeline`).then((r) => setData(r.data)).catch((e) => setError(errorMessage(e)));
  }, [date]);

  const rows = useMemo(() => {
    if (!data) return [];
    return data.rows
      .map((r) => ({ ...r, bars: tab === 'ALL' ? r.bars : r.bars.filter((b) => b.kind === tab) }))
      .filter((r) => r.bars.length > 0);
  }, [data, tab]);

  const hours = data ? Array.from({ length: data.endHour - data.startHour }, (_, i) => data.startHour + i) : [];
  const tabLabel = TABS.find((t) => t.key === tab).label;

  return (
    <Modal title="참여 현황" onClose={onClose} wide footer={<button className="btn" onClick={onClose}>닫기</button>}>
      <div className="tabs-pill">
        {TABS.map((t) => (
          <button key={t.key} className={tab === t.key ? 'active' : ''} onClick={() => setTab(t.key)}>{t.label}</button>
        ))}
      </div>

      {error && <p className="error-text">{error}</p>}
      {!data && !error && <div className="loading">불러오는 중…</div>}

      {data && (
        <>
          <p className="tl-summary">
            {formatDate(date)} · {tabLabel} 참여 <b>{rows.length}명</b> · 회원별 가나다순(게스트는 해당 회원 바로 아래)
          </p>
          <p className="tl-help">세로는 참여자, 가로는 시간입니다. 연두색은 공식 일정, 하늘색은 개별 일정이에요.</p>

          {rows.length === 0 ? (
            <div className="empty">참여자가 없어요.</div>
          ) : (
            <div className="tl-table">
              <div className="tl-fixed">
                <div className="tl-head-cell">현황</div>
                {rows.map((r, i) => (
                  <div key={i} className={`tl-name-cell ${r.guest ? 'guest' : ''}`}>
                    <b>{r.guest ? `└ ${personLabel(r)}` : personLabel(r)}</b>
                    <span>
                      {formatTime(r.bars[0].start)}~{formatTime(r.bars[0].end)}
                      {r.bars.length > 1 ? ` 외 ${r.bars.length - 1}` : ''}
                    </span>
                  </div>
                ))}
              </div>
              <div className="tl-scroll">
                <div style={{ width: hours.length * COL }}>
                  <div className="tl-hours">
                    {hours.map((h) => (
                      <div key={h} className="tl-hour" style={{ width: COL }}>{h % 12 === 0 ? 12 : h % 12}</div>
                    ))}
                  </div>
                  {rows.map((r, i) => (
                    <div key={i} className="tl-row" style={{ backgroundSize: `${COL}px 100%` }}>
                      {r.bars.map((b, j) => {
                        const left = ((toMinutes(b.start) - data.startHour * 60) / 60) * COL;
                        const end = b.end.startsWith('23:59') ? 24 * 60 : toMinutes(b.end);
                        const width = Math.max(((end - toMinutes(b.start)) / 60) * COL, 6);
                        return (
                          <div key={j} className={`tl-bar ${b.kind === 'MEETUP' ? 'meetup' : ''}`}
                            style={{ left, width }} title={`${b.title} ${formatTime(b.start)}~${formatTime(b.end)}`} />
                        );
                      })}
                    </div>
                  ))}
                </div>
              </div>
            </div>
          )}
        </>
      )}
    </Modal>
  );
}
