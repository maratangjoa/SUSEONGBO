import { useState } from 'react';
import api, { errorMessage } from '../api/client';
import { formatDate, roomText, timeRange, twoDigitYear } from '../utils/format';
import GuestEditor, { cleanGuests } from './GuestEditor';
import Sheet from './Sheet';

/** 공식 일정(정모) 참여 시간 등록·수정 */
export default function OfficialJoinSheet({ official, onClose, onSaved }) {
  const mine = official.myParticipation;
  const [start, setStart] = useState((mine?.startTime || official.startTime).slice(0, 5));
  const [end, setEnd] = useState((mine?.endTime || official.endTime).slice(0, 5));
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

  const save = () => call(() => api.put(`/official-schedules/${official.id}/participation`, {
    startTime: start, endTime: end, guests: cleanGuests(guests),
  }));
  const cancel = () => window.confirm('정모 참여를 취소할까요? 함께 등록한 게스트도 취소돼요.')
    && call(() => api.delete(`/official-schedules/${official.id}/participation`));

  return (
    <Sheet title={mine ? '정모 참여 수정' : '정모 참여하기'} onClose={onClose}
      footer={<>
        {mine && <button className="btn btn-danger" onClick={cancel} disabled={busy}>참여 취소</button>}
        <button className="btn btn-primary" onClick={save} disabled={busy}>{mine ? '저장' : '참여하기'}</button>
      </>}>
      <div className="panel" style={{ background: 'var(--primary-soft)', boxShadow: 'none', marginBottom: 18 }}>
        <b>{official.title}</b>
        <p className="muted">{formatDate(official.date)} · {timeRange(official.startTime, official.endTime)}
          {` · ${roomText(official.room)}`}</p>
        {official.memo && <p className="muted" style={{ marginTop: 4 }}>{official.memo}</p>}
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
      {error && <p className="error">{error}</p>}
    </Sheet>
  );
}
