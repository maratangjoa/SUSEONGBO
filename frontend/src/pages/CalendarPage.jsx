import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import BringGames from '../components/BringGames';
import Icon from '../components/Icon';
import MeetupCard from '../components/MeetupCard';
import OfficialJoinSheet from '../components/OfficialJoinSheet';
import RoomSheet from '../components/RoomSheet';
import TimelineSheet from '../components/TimelineSheet';
import { WEEKDAYS, formatShortDate, formatTime, parseDate, roomText, timeRange, todayIso } from '../utils/format';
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
  const [gamesKey, setGamesKey] = useState(0);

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
    setGamesKey((k) => k + 1); // 참여·취소하면 가져올 게임 목록도 다시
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
  const past = selected < today;
  const canRoom = Boolean(o?.myParticipation) || isManager;

  return (
    <>
      {error && <p className="error">{error}</p>}

      <section className="panel cal">
        <div className="cal-top">
          <button className="icon-btn" onClick={() => move(-1)} aria-label="이전 달"><Icon name="left" /></button>
          <h1>{ym.year}. {String(ym.month).padStart(2, '0')}</h1>
          <button className="icon-btn" onClick={() => move(1)} aria-label="다음 달"><Icon name="right" /></button>
          <button className="btn btn-sm btn-soft cal-today" onClick={goToday}>오늘</button>
        </div>
        <div className="cal-week">
          {WEEKDAYS.map((w, i) => <span key={w} className={i === 0 ? 'sun' : i === 6 ? 'sat' : ''}>{w}</span>)}
        </div>
        <div className="cal-grid">
          {cells.map((d, i) => {
            if (!d) return <span key={`b${i}`} />;
            const dow = parseDate(d.date).getDay();
            const cls = ['cal-day', d.date === selected && 'sel', d.date === today && 'today',
              dow === 0 && 'sun', dow === 6 && 'sat'].filter(Boolean).join(' ');
            return (
              <button key={d.date} className={cls} onClick={() => pick(d.date)}
                aria-label={`${d.date} 공식일정 ${d.officialCount}명, 벙 ${d.meetupCount}개${d.joinedOfficial ? ', 내가 공식일정 참여' : ''}`}>
                <span className={`num ${d.joinedOfficial ? 'joined' : ''}`}>{Number(d.date.slice(8))}</span>
                <span className="marks">
                  {d.officialCount > 0 && <span className="m-off"><em>공</em>{d.officialCount}</span>}
                  {d.meetupCount > 0 && <span className="m-meet"><em>벙</em>{d.meetupCount}</span>}
                </span>
              </button>
            );
          })}
        </div>
        <div className="cal-legend">
          <span><i className="l-off" /> 공식일정</span>
          <span><i className="l-meet" /> 벙 개수 (개별일정)</span>
          <span><i className="l-joined" /> 내가 공식일정 참여</span>
          <span><i className="l-today" /> 오늘</span>
        </div>
      </section>

      <div className="section-head">
        <h2>{formatShortDate(selected)}</h2>
        <button onClick={() => setSheet('timeline')}><Icon name="chart" size={16} /> 시간표</button>
      </div>

      {!detail ? <div className="loading">불러오는 중…</div> : (
        <div className="stack">
          <div className="official">
            <div className="between">
              <span className="tag primary">공식일정</span>
              <span className="muted">{o.participantCount ? `${o.participantCount}명 참여` : '아직 참여자 없음'}</span>
            </div>
            <p className="official-desc">원하는 시간에 모여 아무 게임이나 해요</p>
            <p className="muted official-line">
              <Icon name="door" size={14} /> {roomText(o.room)}
              {canRoom && !past && <button className="room-edit" onClick={() => setSheet('room')}>방 번호 수정</button>}
            </p>
            {o.firstStart && (
              <p className="muted official-line"><Icon name="clock" size={14} /> 참여 시간대 {formatTime(o.firstStart)} ~ {formatTime(o.lastEnd)}</p>
            )}
            {o.myParticipation && (
              <p className="official-mine">내 참여 {timeRange(o.myParticipation.startTime, o.myParticipation.endTime)}
                {o.myParticipation.guests.length > 0 && ` + 게스트 ${o.myParticipation.guests.length}명`}</p>
            )}
            {!past && (
              <button className="btn btn-primary btn-block" style={{ marginTop: 12 }} onClick={() => setSheet('join')}>
                {o.myParticipation ? '내 시간 바꾸기' : '이 날 공식일정 참여하기'}
              </button>
            )}
            {o.id && <BringGames date={selected} refreshKey={gamesKey} />}
          </div>

          {detail.meetups.map((m) => <MeetupCard key={m.id} meetup={m} />)}
          {!past && (
            <Link to={`/meetups/new?date=${selected}`} className="btn btn-block add-meetup">
              <Icon name="plus" size={18} /> 이 날 벙 만들기 (게임 정해서 모집)
            </Link>
          )}
        </div>
      )}

      {sheet === 'timeline' && <TimelineSheet date={selected} onClose={() => setSheet(null)} />}
      {sheet === 'join' && <OfficialJoinSheet date={selected} official={o} onClose={() => setSheet(null)} onSaved={reload} />}
      {sheet === 'room' && (
        <RoomSheet url={`/official/${selected}/room`} room={o.room} onClose={() => setSheet(null)} onSaved={reload}
          notice="저장하면 같은 날 공식일정 참여자에게 알림이 가요." />
      )}
    </>
  );
}
