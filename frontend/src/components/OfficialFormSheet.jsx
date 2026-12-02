import { useState } from 'react';
import api, { errorMessage } from '../api/client';
import { formatDate, roomText } from '../utils/format';
import Sheet from './Sheet';

/** (방장·부방장) 공식 일정 등록·수정·삭제. date 가 없으면 날짜도 입력 */
export default function OfficialFormSheet({ date, official, onClose, onSaved }) {
  const [form, setForm] = useState({
    date: date || official?.date || '',
    title: official?.title || '정모',
    startTime: official?.startTime?.slice(0, 5) || '13:00',
    endTime: official?.endTime?.slice(0, 5) || '22:00',
    room: official?.room || '',
    memo: official?.memo || '',
  });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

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
  const save = () => call(() => (official
    ? api.put(`/official-schedules/${official.id}`, form)
    : api.post('/official-schedules', form)));
  const remove = () => window.confirm('공식 일정을 삭제할까요? 참여 기록도 함께 삭제돼요.')
    && call(() => api.delete(`/official-schedules/${official.id}`));

  return (
    <Sheet title={official ? '공식 일정 수정' : '공식 일정 열기'} onClose={onClose}
      footer={<>
        {official && <button className="btn btn-danger" onClick={remove} disabled={busy}>삭제</button>}
        <button className="btn btn-primary" onClick={save} disabled={busy || !form.date}>저장</button>
      </>}>
      {date || official ? (
        <p className="muted" style={{ marginBottom: 14 }}>{formatDate(form.date)}</p>
      ) : (
        <div className="field">
          <label>날짜</label>
          <input type="date" className="input" value={form.date} onChange={set('date')} />
        </div>
      )}
      <div className="field">
        <label>제목</label>
        <input className="input" value={form.title} onChange={set('title')} maxLength={100} />
      </div>
      <div className="field">
        <span className="label">운영 시간</span>
        <div className="two">
          <input type="time" className="input" value={form.startTime} onChange={set('startTime')} />
          <input type="time" className="input" value={form.endTime} onChange={set('endTime')} />
        </div>
      </div>
      <div className="field">
        <label>방 번호 (나중에 정해도 돼요)</label>
        <input className="input" value={form.room} onChange={set('room')} maxLength={30} placeholder="예: 3 · 비워두면 방 미정" />
        <p className="hint">{roomText(form.room)}</p>
      </div>
      <div className="field">
        <label>메모</label>
        <textarea className="textarea" value={form.memo} onChange={set('memo')} maxLength={500} />
      </div>
      <p className="hint">{official ? '저장하면 이 정모에 참여한 회원에게 알림이 가요.' : '저장하면 전체 회원에게 알림이 가요.'}</p>
      {error && <p className="error">{error}</p>}
    </Sheet>
  );
}
