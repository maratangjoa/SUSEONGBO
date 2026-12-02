import { useState } from 'react';
import { formatDate, meetupTitle, personLabel, timeRange } from '../utils/format';
import MeetupDetailModal from './MeetupDetail';
import './MeetupCard.css';

export default function MeetupCard({ meetup: m, detailed = true, onChanged }) {
  const [open, setOpen] = useState(false);
  const others = m.participants.filter((p) => !p.host);
  const labels = others.map((p) => (p.guest ? `${personLabel(p)}(게스트)` : personLabel(p)));

  return (
    <article className="meetup-card">
      <div className="meetup-badges">
        {m.recruiting ? <span className="badge badge-green">모집 중</span> : <span className="badge badge-gray">모집 마감</span>}
        {m.mine && <span className="badge badge-blue">내가 만든 일정</span>}
        {!m.mine && m.myStatus === 'CONFIRMED' && <span className="badge badge-orange">참여 확정</span>}
        {m.myStatus === 'PENDING' && <span className="badge badge-orange">승인 대기</span>}
      </div>
      <h3 className="meetup-title">{meetupTitle(m)}</h3>
      <p className="meetup-line">📆 <b>{formatDate(m.date)}</b> · {timeRange(m.startTime, m.endTime)}</p>
      {m.location && <p className="meetup-line">📍 {m.location}</p>}
      <p className="meetup-line">👤 주최 <b>{personLabel(m.host)}</b></p>

      {detailed && (
        <>
          <div className="meetup-divider" />
          <p className="meetup-people">
            🤝 확정 참여자: {labels.length ? labels.join(', ') : '아직 확정된 참여자가 없어요'}
          </p>
        </>
      )}

      <div className="meetup-foot">
        <span className={m.recruiting ? 'meetup-count' : 'meetup-count closed'}>
          {m.participantCount}/{m.capacity}명 · {m.recruiting ? `남은 자리 ${m.remaining}명` : '마감'}
          {m.pendingCount > 0 && <span className="meetup-wait"> · 대기 {m.pendingCount}</span>}
        </span>
        <button className="btn btn-small" onClick={() => setOpen(true)}>자세히 보기 →</button>
      </div>

      {open && <MeetupDetailModal id={m.id} onClose={() => setOpen(false)} onChanged={onChanged} />}
    </article>
  );
}
