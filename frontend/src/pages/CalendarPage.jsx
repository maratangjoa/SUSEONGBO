import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import Icon from '../components/Icon';
import MeetupCard from '../components/MeetupCard';
import OfficialFormSheet from '../components/OfficialFormSheet';
import OfficialJoinSheet from '../components/OfficialJoinSheet';
import RoomSheet from '../components/RoomSheet';
import TimelineSheet from '../components/TimelineSheet';
import { WEEKDAYS, formatShortDate, parseDate, roomText, timeRange, todayIso } from '../utils/format';
import './CalendarPage.css';

export default function CalendarPage() {
  const { isManager } = useAuth();
  const [params, setParams] = useSearchParams();
  const selected = params.get('date') || todayIso();
  const sel = parseDate(selected);
  const [ym, setYm] = useState({ year: sel.getFullYear(), month: sel.getMonth() + 1 });
  const [days, setDays] = useState([]);
  const [detail, setDetail] = useState(null);
  const [sheet, setSheet] = useState(null);
  const [error, setError] = useState('');

  const loadMonth = useCallback(() => {
    api.get('/calendar', { params: ym }).then((r) => setDays(r.data.days)).catch((e) => setError(errorMessage(e)));
  }, [ym]);
  const loadDay = useCallback(() => {
    setDetail(null);
    api.get(`/calendar/${selected}`).then((r) => setDetail(r.data)).catch((e) => setError(errorMessage(e)));
  }, [selected]);

  useEffect(loadMonth, [loadMonth]);
  useEffect(loadDay, [loadDay]);

  const reload = () => {
    loadMonth();
    loadDay();
  };
  const move = (diff) => setYm(({ year, month }) => {
    const d = new Date(year, month - 1 + diff, 1);
    return { year: d.getFullYear(), month: d.getMonth() + 1 };
  });
  const pick = (date) => setParams({ date }, { replace: true });
  const goToday = () => {
    const t = new Date();
    setYm({ year: t.getFullYear(), month: t.getMonth() + 1 });
    pick(todayIso());
  };

  const lead = new Date(ym.year, ym.month - 1, 1).getDay();
  const cells = [...Array(lead).fill(null), ...days];
  while (cells.length % 7) cells.push(null);
  const today = todayIso();
  const o = detail?.official;

  return (
    <>
      <div className="cal-top">
        <button className="icon-btn" onClick={() => move(-1)} aria-label="이전 달"><Icon name="left" /></button>
        <h1>{ym.year}. {String(ym.month).padStart(2, '0')}</h1>
        <button className="icon-btn" onClick={() => move(1)} aria-label="다음 달"><Icon name="right" /></button>
        <button className="btn btn-sm btn-soft cal-today" onClick={goToday}>오늘</button>
      </div>
      {error && <p className="error">{error}</p>}

      <section className="panel cal">
        <div className="cal-week">
          {WEEKDAYS.map((w, i) => <span key={w} className={i === 0 ? 'sun' : i === 6 ? 'sat' : ''}>{w}</span>)}
        </div>
        <div className="cal-grid">
          {cells.map((d, i) => {
            if (!d) return <span key={`b${i}`} />;
            const dow = parseDate(d.date).getDay();
            const cls = ['cal-day', d.date === selected && 'sel', d.date === today && 'today', d.joined && 'joined',
              dow === 0 && 'sun', dow === 6 && 'sat'].filter(Boolean).join(' ');
            return (
              <button key={d.date} className={cls} onClick={() => pick(d.date)}>
                <span className="num">{Number(d.date.slice(8))}</span>
                <span className="marks">
                  {d.hasOfficial && <span className="pad">{d.officialCount || ''}</span>}
                  {Array.from({ length: Math.min(d.meetupCount, 3) }).map((_, k) => <span key={k} className="dot" />)}
                </span>
              </button>
            );
          })}
        </div>
        <div className="cal-legend">
          <span><i className="pad" /> 정모 (숫자=참여 인원)</span>
          <span><i className="dot" /> 벙</span>
          <span><i className="ring" /> 내가 참여</span>
        </div>
      </section>

      <div className="section-head">
        <h2>{formatShortDate(selected)}</h2>
        <button onClick={() => setSheet('timeline')}><Icon name="chart" size={16} /> 시간표</button>
      </div>

      {!detail ? <div className="loading">불러오는 중…</div> : (
        <div className="stack">
          {o ? (
            <div className="official">
              <div className="between">
                <span className="tag primary">정모</span>
                <span className="muted">{o.participantCount}명 참여</span>
              </div>
              <h3>{o.title}</h3>
              <p className="muted"><Icon name="clock" size={14} /> {timeRange(o.startTime, o.endTime)}
                {' · '}<Icon name="door" size={14} /> {roomText(o.room)}
                {isManager && <button className="room-edit" onClick={() => setSheet('room')}>수정</button>}</p>
              {o.memo && <p className="official-memo">{o.memo}</p>}
              {o.myParticipation && (
                <p className="official-mine">내 참여 {timeRange(o.myParticipation.startTime, o.myParticipation.endTime)} 참여
                  {o.myParticipation.guests.length > 0 && ` + 게스트 ${o.myParticipation.guests.length}명`}</p>
              )}
              <div className="row" style={{ marginTop: 12 }}>
                <button className="btn btn-primary" style={{ flex: 1 }} onClick={() => setSheet('join')}>
                  {o.myParticipation ? '참여 시간 바꾸기' : '정모 참여하기'}
                </button>
                {isManager && <button className="btn" onClick={() => setSheet('edit')}><Icon name="edit" size={18} /></button>}
              </div>
            </div>
          ) : (
            <div className="panel empty" style={{ padding: 18 }}>
              이 날은 정모가 없어요.
              {isManager && <button className="btn btn-soft btn-sm" onClick={() => setSheet('create')}>공식 일정 열기</button>}
            </div>
          )}

          {detail.meetups.map((m) => <MeetupCard key={m.id} meetup={m} />)}
          {selected >= today && (
            <Link to={`/meetups/new?date=${selected}`} className="btn btn-block add-meetup">
              <Icon name="plus" size={18} /> 이 날 벙 만들기
            </Link>
          )}
        </div>
      )}

      {sheet === 'timeline' && <TimelineSheet date={selected} onClose={() => setSheet(null)} />}
      {sheet === 'room' && (
        <RoomSheet url={`/official-schedules/${o.id}/room`} room={o.room} onClose={() => setSheet(null)} onSaved={reload}
          notice="저장하면 이 정모에 참여한 회원에게 알림이 가요." />
      )}
      {sheet === 'join' && <OfficialJoinSheet official={o} onClose={() => setSheet(null)} onSaved={reload} />}
      {(sheet === 'edit' || sheet === 'create') && (
        <OfficialFormSheet date={selected} official={sheet === 'edit' ? o : null} onClose={() => setSheet(null)} onSaved={reload} />
      )}
    </>
  );
}
