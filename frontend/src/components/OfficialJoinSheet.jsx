import { useState } from 'react';
import api, { errorMessage } from '../api/client';
import { formatDate, roomText, twoDigitYear } from '../utils/format';
import GuestEditor, { cleanGuests } from './GuestEditor';
import Sheet from './Sheet';

/** 공식일정 참여 등록·수정: 원하는 시간에 와서 아무 게임이나 (게임 정해진 벙과 다름) */
export default function OfficialJoinSheet({ date, official, onClose, onSaved }) {
  const mine = official?.myParticipation;
  const [start, setStart] = useState(mine?.startTime?.slice(0, 5) || '14:00');
  const [end, setEnd] = useState(mine?.endTime?.slice(0, 5) || '18:00');
  const [guests, setGuests] = useState((mine?.guests || []).map((g) => ({
    name: g.name, birthYear: twoDigitYear(g.birthYear), gender: g.gender ?? '',
  })));
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const call = async (fn) => {
    setBusy(true);
    setError('');
    try {
      await fn();
      onSaved?.();
      onClose();
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  };
  const save = () => call(() => api.put(`/official/${date}/participation`, { startTime: start, endTime: end, guests: cleanGuests(guests) }));
  const cancel = () => window.confirm('공식일정 참여를 취소할까요? 함께 등록한 게스트도 취소돼요.')
    && call(() => api.delete(`/official/${date}/participation`));

  return (
    <Sheet title={mine ? '공식일정 시간 바꾸기' : '공식일정 참여하기'} onClose={onClose}
      footer={<>
        {mine && <button className="btn btn-danger" onClick={cancel} disabled={busy}>참여 취소</button>}
        <button className="btn btn-primary" onClick={save} disabled={busy}>{mine ? '저장' : '참여하기'}</button>
      </>}>
      <div className="panel" style={{ background: 'var(--primary-soft)', boxShadow: 'none', marginBottom: 18 }}>
        <b>{formatDate(date)} 공식일정</b>
        <p className="muted">원하는 시간에 모여 아무 게임이나 해요 · {roomText(official?.room)}
          {official?.participantCount ? ` · 지금 ${official.participantCount}명` : ''}</p>
      </div>
      <div className="field">
        <span className="label">몇 시부터 몇 시까지 있을까요?</span>
        <div className="two">
          <input type="time" className="input" value={start} onChange={(e) => setStart(e.target.value)} />
          <input type="time" className="input" value={end} onChange={(e) => setEnd(e.target.value)} />
        </div>
        <p className="hint">자정까지면 23:59로 입력해 주세요.</p>
      </div>
      <div className="field">
        <span className="label">같이 오는 게스트</span>
        <GuestEditor guests={guests} onChange={setGuests} />
      </div>
      <p className="hint">{mine ? '시간을 바꾸면 같은 날 참여한 사람에게 알림이 가요.' : '참여하면 같은 날 참여한 사람에게만 알림이 가요.'}</p>
      {error && <p className="error">{error}</p>}
    </Sheet>
  );
}
