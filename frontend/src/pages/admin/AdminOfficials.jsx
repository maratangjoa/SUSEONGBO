import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../../api/client';
import Icon from '../../components/Icon';
import RoomSheet from '../../components/RoomSheet';
import { formatShortDate, formatTime, roomText } from '../../utils/format';
import AdminTabs from './AdminTabs';

/** 공식일정 현황: 회원들이 참여 등록한 날짜별 인원·시간대, 방 번호 관리 */
export default function AdminOfficials() {
  const now = new Date();
  const [ym, setYm] = useState({ year: now.getFullYear(), month: now.getMonth() + 1 });
  const [list, setList] = useState(null);
  const [room, setRoom] = useState(null);
  const [error, setError] = useState('');

  const load = useCallback(() => {
    api.get('/admin/official-schedules', { params: ym }).then((r) => setList(r.data)).catch((e) => setError(errorMessage(e)));
  }, [ym]);
  useEffect(load, [load]);

  const move = (diff) => setYm(({ year, month }) => {
    const d = new Date(year, month - 1 + diff, 1);
    return { year: d.getFullYear(), month: d.getMonth() + 1 };
  });

  return (
    <>
      <AdminTabs />
      <div className="adm-month">
        <button className="icon-btn" onClick={() => move(-1)}><Icon name="left" /></button>
        <b>{ym.year}년 {ym.month}월</b>
        <button className="icon-btn" onClick={() => move(1)}><Icon name="right" /></button>
      </div>
      <p className="muted" style={{ margin: '0 4px 10px' }}>공식일정은 회원 누구나 원하는 날·시간에 참여를 등록해요. 참여자가 있는 날만 보여요.</p>
      {error && <p className="error">{error}</p>}
      <section className="panel" style={{ padding: '4px 14px' }}>
        {list?.length === 0 && <div className="empty">이 달에는 공식일정 참여 등록이 없어요</div>}
        {list?.map((o) => (
          <div key={o.id} className="list-row">
            <span className="tag primary">{formatShortDate(o.date)}</span>
            <Link to={`/calendar?date=${o.date}`} className="grow">
              <b>{o.participantCount}명{o.guestCount ? ` + 게스트 ${o.guestCount}` : ''}</b>
              <span className="tiny" style={{ display: 'block' }}>
                {o.firstStart ? `${formatTime(o.firstStart)} ~ ${formatTime(o.lastEnd)}` : '-'} · {roomText(o.room)}
              </span>
            </Link>
            <button className="btn btn-sm" onClick={() => setRoom(o)}><Icon name="door" size={16} /> 방</button>
          </div>
        ))}
      </section>
      {room && (
        <RoomSheet url={`/official/${room.date}/room`} room={room.room} onClose={() => setRoom(null)} onSaved={load}
          notice="저장하면 그날 공식일정 참여자에게 알림이 가요." />
      )}
    </>
  );
}
