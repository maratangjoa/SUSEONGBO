import { useCallback, useEffect, useState } from 'react';
import api, { errorMessage } from '../../api/client';
import Icon from '../../components/Icon';
import OfficialFormSheet from '../../components/OfficialFormSheet';
import { formatShortDate, roomText, timeRange } from '../../utils/format';
import AdminTabs from './AdminTabs';

export default function AdminOfficials() {
  const now = new Date();
  const [ym, setYm] = useState({ year: now.getFullYear(), month: now.getMonth() + 1 });
  const [list, setList] = useState(null);
  const [sheet, setSheet] = useState(null);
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
      <div className="between">
        <div className="adm-month">
          <button className="icon-btn" onClick={() => move(-1)}><Icon name="left" /></button>
          <b>{ym.year}년 {ym.month}월</b>
          <button className="icon-btn" onClick={() => move(1)}><Icon name="right" /></button>
        </div>
        <button className="btn btn-sm btn-primary" onClick={() => setSheet({})}><Icon name="plus" size={16} /> 정모 열기</button>
      </div>
      {error && <p className="error">{error}</p>}
      <section className="panel" style={{ padding: '4px 14px' }}>
        {list?.length === 0 && <div className="empty">이 달에 등록된 공식 일정이 없어요</div>}
        {list?.map((o) => (
          <button key={o.id} className="list-row" onClick={() => setSheet({ official: o })}>
            <span className="tag primary">{formatShortDate(o.date)}</span>
            <span className="grow">
              <b>{o.title}</b>
              <span className="tiny" style={{ display: 'block' }}>{timeRange(o.startTime, o.endTime)} · {roomText(o.room)}</span>
            </span>
            <span className="tiny">{o.participantCount}명{o.guestCount ? ` +게스트 ${o.guestCount}` : ''}</span>
            <Icon name="edit" size={18} />
          </button>
        ))}
      </section>
      {sheet && <OfficialFormSheet official={sheet.official} onClose={() => setSheet(null)} onSaved={load} />}
    </>
  );
}
