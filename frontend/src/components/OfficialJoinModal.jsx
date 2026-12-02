import { useState } from 'react';
import api, { errorMessage } from '../api/client';
import { formatDate, formatTime, timeRange, twoDigitYear } from '../utils/format';
import GuestEditor, { cleanGuests } from './GuestEditor';
import Modal from './Modal';

/** 공식 일정 참여 시간 입력 (+게스트) */
export default function OfficialJoinModal({ official, onClose, onSaved }) {
  const mine = official.myParticipation;
  const [start, setStart] = useState(formatTime(mine?.startTime || official.startTime));
  const [end, setEnd] = useState(toInputTime(mine?.endTime || official.endTime));
  const [guests, setGuests] = useState(
    (mine?.guests || []).map((g) => ({ name: g.name, birthYear: twoDigitYear(g.birthYear), gender: g.gender ?? '' }))
  );
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const save = async () => {
    setError('');
    if (!start || !end) return setError('참여 시간을 입력해 주세요.');
    setBusy(true);
    try {
      const { data } = await api.put(`/official-schedules/${official.id}/participation`, {
        startTime: start,
        endTime: end === '24:00' ? '23:59' : end,
        guests: cleanGuests(guests),
      });
      onSaved?.(data);
      onClose();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  const cancel = async () => {
    if (!window.confirm('공식 일정 참여를 취소할까요? (함께 등록한 게스트도 취소됩니다)')) return;
    setBusy(true);
    try {
      await api.delete(`/official-schedules/${official.id}/participation`);
      onSaved?.(null);
      onClose();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal
      title={mine ? '공식 일정 참여 수정' : '공식 일정 참여'}
      onClose={onClose}
      footer={
        <>
          {mine && <button className="btn btn-danger" onClick={cancel} disabled={busy}>참여 취소</button>}
          <button className="btn btn-primary" onClick={save} disabled={busy}>{mine ? '수정' : '참여하기'}</button>
        </>
      }
    >
      <div className="card" style={{ background: 'var(--green-soft)', boxShadow: 'none' }}>
        <b>{official.title}</b>
        <p className="muted" style={{ margin: '6px 0 0' }}>
          {formatDate(official.date)} · 운영 {timeRange(official.startTime, official.endTime)}
          {official.location && <> · 📍 {official.location}</>}
        </p>
        {official.memo && <p className="muted" style={{ margin: '6px 0 0' }}>{official.memo}</p>}
      </div>

      <div className="field">
        <span className="label">내 참여 시간</span>
        <div className="inline">
          <input type="time" className="input" value={start} onChange={(e) => setStart(e.target.value)} />
          <span style={{ flex: '0 0 auto' }}>~</span>
          <input type="time" className="input" value={end === '24:00' ? '23:59' : end} onChange={(e) => setEnd(e.target.value)} />
        </div>
        <p className="hint">자정까지라면 23:59 로 입력하세요.</p>
      </div>

      <div className="field">
        <span className="label">함께 오는 게스트 (선택)</span>
        <GuestEditor guests={guests} onChange={setGuests} />
      </div>

      {error && <p className="error-text">{error}</p>}
    </Modal>
  );
}

const toInputTime = (t) => (t ? t.slice(0, 5) : '');
