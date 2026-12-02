import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import api, { errorMessage } from '../../api/client';
import { useAuth } from '../../auth/AuthContext';
import OfficialFormModal from '../../components/OfficialFormModal';
import OfficialJoinModal from '../../components/OfficialJoinModal';
import TimelineModal from '../../components/TimelineModal';
import { formatShortDate, parseDate, todayIso } from '../../utils/format';
import './CalendarTab.css';

const WEEK = ['일', '월', '화', '수', '목', '금', '토'];

export default function CalendarTab({ onChanged }) {
  const now = new Date();
  const [ym, setYm] = useState({ year: now.getFullYear(), month: now.getMonth() + 1 });
  const [days, setDays] = useState([]);
  const [error, setError] = useState('');
  const [menu, setMenu] = useState(null); // { date, day, x, y }
  const [modal, setModal] = useState(null); // { type, date, official }
  const gridRef = useRef(null);
  const navigate = useNavigate();
  const { isManager } = useAuth();
  const today = todayIso();

  const load = useCallback(() => {
    api
      .get('/calendar', { params: ym })
      .then((r) => setDays(r.data.days))
      .catch((e) => setError(errorMessage(e)));
  }, [ym]);

  useEffect(load, [load]);

  const move = (diff) => {
    setMenu(null);
    setYm(({ year, month }) => {
      const d = new Date(year, month - 1 + diff, 1);
      return { year: d.getFullYear(), month: d.getMonth() + 1 };
    });
  };

  const goToday = () => {
    setMenu(null);
    setYm({ year: now.getFullYear(), month: now.getMonth() + 1 });
  };

  // 날짜 칸 위치 기준으로 메뉴를 띄움
  const openMenu = (day, e) => {
    const grid = gridRef.current.getBoundingClientRect();
    const cell = e.currentTarget.getBoundingClientRect();
    const MENU_W = 200;
    let x = cell.left - grid.left + cell.width / 2 - MENU_W / 2;
    x = Math.max(0, Math.min(x, grid.width - MENU_W));
    const y = cell.bottom - grid.top + 4;
    setMenu(menu?.date === day.date ? null : { date: day.date, day, x, y });
  };

  // 공식 일정 정보 불러와서 참여/등록 모달 열기
  const openOfficial = async (date) => {
    setMenu(null);
    try {
      const { data } = await api.get(`/calendar/${date}`);
      if (data.official) setModal({ type: 'join', date, official: data.official });
      else if (isManager) setModal({ type: 'create', date });
      else alert('이 날짜에는 공식 일정이 없어요.');
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const afterSave = () => {
    load();
    onChanged?.();
  };

  const first = new Date(ym.year, ym.month - 1, 1).getDay();
  const cells = [...Array(first).fill(null), ...days];
  while (cells.length % 7 !== 0) cells.push(null);

  return (
    <section className="card cal-card">
      <div className="cal-head">
        <h2>{ym.year}년 {ym.month}월</h2>
        <div className="cal-nav">
          <button onClick={() => move(-1)} aria-label="이전 달">‹</button>
          <button onClick={goToday}>오늘</button>
          <button onClick={() => move(1)} aria-label="다음 달">›</button>
        </div>
      </div>
      {error && <p className="error-text">{error}</p>}

      <div className="cal-week">
        {WEEK.map((w, i) => (
          <span key={w} className={i === 0 ? 'sun' : i === 6 ? 'sat' : ''}>{w}</span>
        ))}
      </div>

      <div className="cal-grid" ref={gridRef}>
        {cells.map((d, i) => {
          if (!d) return <div key={`e${i}`} className="cal-cell empty" />;
          const dow = parseDate(d.date).getDay();
          const cls = [
            'cal-cell',
            d.hasOfficial ? 'official' : '',
            menu?.date === d.date ? 'selected' : '',
          ].join(' ');
          return (
            <button key={d.date} className={cls} onClick={(e) => openMenu(d, e)}>
              <span className="cal-top">
                <span className={`cal-num ${dow === 0 ? 'sun' : dow === 6 ? 'sat' : ''} ${d.date === today ? 'today' : ''}`}>
                  {Number(d.date.slice(8))}
                </span>
                {d.joined && <span className="cal-check">✓</span>}
              </span>
              <span className="cal-people"><b>{d.officialCount}</b>명</span>
              {d.meetupCount > 0 && <span className="cal-meetups">{d.meetupCount}건</span>}
            </button>
          );
        })}

        {menu && (
          <div className="day-menu" style={{ left: menu.x, top: menu.y }}>
            <div className="day-menu-title">{formatShortDate(menu.date)}</div>
            <button className="day-menu-item green" onClick={() => openOfficial(menu.date)}>
              {menu.day.hasOfficial ? '공식 일정 참여' : isManager ? '공식 일정 등록' : '공식 일정 없음'}
            </button>
            <button className="day-menu-item blue" onClick={() => navigate(`/meetups/new?date=${menu.date}`)}>
              개별 일정 생성
            </button>
            <button className="day-menu-item" onClick={() => { setModal({ type: 'timeline', date: menu.date }); setMenu(null); }}>
              전체 현황
            </button>
            <button className="day-menu-item" onClick={() => navigate(`/days/${menu.date}`)}>상세 보기</button>
          </div>
        )}
      </div>

      <p className="cal-legend">
        <span className="legend-box" /> 공식 일정 있는 날 · <b>N명</b> 공식 일정 참여 인원 · <b>N건</b> 개별 일정 · ✓ 내가 참여
      </p>

      {modal?.type === 'timeline' && <TimelineModal date={modal.date} onClose={() => setModal(null)} />}
      {modal?.type === 'join' && (
        <OfficialJoinModal official={modal.official} onClose={() => setModal(null)} onSaved={afterSave} />
      )}
      {modal?.type === 'create' && (
        <OfficialFormModal date={modal.date} onClose={() => setModal(null)} onSaved={afterSave} />
      )}
    </section>
  );
}
