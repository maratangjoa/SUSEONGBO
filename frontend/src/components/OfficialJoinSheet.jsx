import { useState } from 'react';
import api, { errorMessage } from '../api/client';
import { formatDate, roomText, twoDigitYear } from '../utils/format';
import { defaultTimes, isPast, pastMessage, useMinuteTick } from '../utils/time';
import GuestEditor, { cleanGuests } from './GuestEditor';
import Sheet from './Sheet';

/** 공식일정 참여 등록·수정: 원하는 시간에 와서 아무 게임이나 (게임 정해진 벙과 다름) */
export default function OfficialJoinSheet({ date, official, onClose, onSaved }) {
  const mine = official?.myParticipation;
  const initial = defaultTimes(); // 기본 18:00~22:00
  const [start, setStart] = useState(mine?.startTime?.slice(0, 5) || initial.start);
  const [end, setEnd] = useState(mine?.endTime?.slice(0, 5) || initial.end);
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
  // 서버와 같은 규칙: 오늘 끝나는 시간이 지났거나, 시작 시간이 지났으면 안 됨
  // (이미 참여 중이고 시작 시간을 그대로 두면 끝나는 시간만 바꾸기 가능)
  const checkPast = () => {
    if (isPast(date, end)) return pastMessage('끝나는 시간').replace('이미 지난', '이미 끝난');
    if (isPast(date, start) && start !== mine?.startTime?.slice(0, 5)) return pastMessage('시작 시간');
    return '';
  };
  useMinuteTick();
  const past = checkPast(); // 지난 시간이면 바로 빨간 글씨 + 버튼 잠금
  const save = () => {
    if (past) {
      setError(past);
      return;
    }
    doSave();
  };
  const doSave = () => call(() => api.put(`/official/${date}/participation`, { startTime: start, endTime: end, guests: cleanGuests(guests) }));
  const cancel = () => window.confirm('공식일정 참여를 취소할까요? 함께 등록한 게스트도 취소돼요.')
    && call(() => api.delete(`/official/${date}/participation`));

  return (
    <Sheet title={mine ? '공식일정 시간 바꾸기' : '공식일정 참여하기'} onClose={onClose}
      footer={<>
        {mine && <button className="btn btn-danger" onClick={cancel} disabled={busy}>참여 취소</button>}
        <button className="btn btn-primary" onClick={save} disabled={busy || Boolean(past)}>{mine ? '저장' : '참여하기'}</button>
      </>}>
      <div className="panel" style={{ background: 'var(--primary-soft)', boxShadow: 'none', marginBottom: 18 }}>
        <b>{formatDate(date)} 공식일정</b>
        <p className="muted">원하는 시간에 모여 아무 게임이나 해요 · {roomText(official?.room)}
          {official?.participantCount ? ` · 지금 ${official.participantCount}명` : ''}</p>
      </div>
      <div className="field">
        <span className="label">몇 시부터 몇 시까지 있을까요?</span>
        <div className="two">
          <input type="time" className={`input${past.startsWith('이미 지난') ? ' input-error' : ''}`} value={start} onChange={(e) => setStart(e.target.value)} aria-invalid={past.startsWith('이미 지난')} />
          <input type="time" className={`input${past.startsWith('이미 끝난') ? ' input-error' : ''}`} value={end} onChange={(e) => setEnd(e.target.value)} aria-invalid={past.startsWith('이미 끝난')} />
        </div>
        {past && <p className="error time-past">{past}</p>}
        <p className="hint">자정까지면 23:59로 입력해 주세요.</p>
      </div>
      <div className="field">
        <span className="label">같이 오는 게스트</span>
        <GuestEditor guests={guests} onChange={setGuests} />
      </div>
      <p className="hint">{mine ? '시간을 바꾸면 같은 날 참여한 사람에게 알림이 가요.' : '참여하면 전체 회원에게 알림이 가요. 시작 1시간 전에는 나에게 알림이 와요.'}</p>
      {error && <p className="error">{error}</p>}
    </Sheet>
  );
}
