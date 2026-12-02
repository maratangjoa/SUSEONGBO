import { Link } from 'react-router-dom';
import { CATEGORY_COLOR, dateParts, roomText, timeRange } from '../utils/format';
import Icon from './Icon';
import './MeetupCard.css';

/** 벙 카드: 왼쪽 날짜 블록 + 오른쪽 정보 + 인원 진행 막대 */
export default function MeetupCard({ meetup: m }) {
  const { m: mon, d, w } = dateParts(m.date);
  const color = CATEGORY_COLOR[m.category];
  const pct = Math.min(100, Math.round((m.participantCount / m.capacity) * 100));
  return (
    <Link to={`/meetups/${m.id}`} className={`mcard ${m.recruiting ? '' : 'closed'}`}>
      <div className="mcard-date" style={{ background: color }}>
        <small>{mon}월</small>
        <b>{d}</b>
        <small>{w}</small>
      </div>
      <div className="mcard-body">
        <div className="mcard-tags">
          <span className="mcard-cat" style={{ color }}>{m.categoryLabel}</span>
          {!m.recruiting && <span className="tag">마감</span>}
          {m.mine && <span className="tag water">내 벙</span>}
          {!m.mine && m.myStatus === 'CONFIRMED' && <span className="tag primary">참여 확정</span>}
          {m.myStatus === 'PENDING' && <span className="tag accent">승인 대기</span>}
        </div>
        <h3 className="mcard-title">{m.title}{m.gmName && <em> · GM {m.gmName}</em>}</h3>
        <p className="mcard-meta">
          <Icon name="clock" size={14} /> {timeRange(m.startTime, m.endTime)}
          <Icon name="door" size={14} /> {roomText(m.room)}
        </p>
        <div className="mcard-cap">
          <div className="mcard-bar"><span style={{ width: `${pct}%`, background: color }} /></div>
          <b>{m.participantCount}/{m.capacity}</b>
          {m.pendingCount > 0 && <span className="tag accent">대기 {m.pendingCount}</span>}
        </div>
        <p className="tiny">주최 {m.host.name}</p>
      </div>
    </Link>
  );
}
