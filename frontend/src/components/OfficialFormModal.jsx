import { useState } from 'react';
import api, { errorMessage } from '../api/client';
import { formatDate } from '../utils/format';
import Modal from './Modal';

/** (방장·운영진) 공식 일정 등록/수정 */
export default function OfficialFormModal({ date, official, onClose, onSaved }) {
  const [form, setForm] = useState({
    title: official?.title || '공식 일정',
    startTime: official?.startTime?.slice(0, 5) || '13:00',
    endTime: official?.endTime?.slice(0, 5) || '22:00',
    location: official?.location || '',
    memo: official?.memo || '',
  });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const save = async () => {
    setBusy(true);
    setError('');
    try {
      const body = { ...form, date };
      const { data } = official
        ? await api.put(`/official-schedules/${official.id}`, body)
        : await api.post('/official-schedules', body);
      onSaved?.(data);
      onClose();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  const remove = async () => {
    if (!window.confirm('공식 일정을 삭제할까요? 참여 기록도 모두 삭제됩니다.')) return;
    setBusy(true);
    try {
      await api.delete(`/official-schedules/${official.id}`);
      onSaved?.(null);
      onClose();
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  };

  return (
    <Modal
      title={official ? '공식 일정 수정' : '공식 일정 등록'}
      onClose={onClose}
      footer={
        <>
          {official && <button className="btn btn-danger" onClick={remove} disabled={busy}>삭제</button>}
          <button className="btn btn-primary" onClick={save} disabled={busy}>저장</button>
        </>
      }
    >
      <p className="muted" style={{ marginTop: 0 }}>{formatDate(date)}</p>
      <div className="field">
        <label>제목</label>
        <input className="input" value={form.title} onChange={set('title')} maxLength={100} />
      </div>
      <div className="field">
        <span className="label">운영 시간</span>
        <div className="inline">
          <input type="time" className="input" value={form.startTime} onChange={set('startTime')} />
          <span style={{ flex: '0 0 auto' }}>~</span>
          <input type="time" className="input" value={form.endTime} onChange={set('endTime')} />
        </div>
      </div>
      <div className="field">
        <label>장소</label>
        <input className="input" value={form.location} onChange={set('location')} maxLength={100} />
      </div>
      <div className="field">
        <label>메모</label>
        <textarea className="textarea" value={form.memo} onChange={set('memo')} maxLength={500} />
      </div>
      {error && <p className="error-text">{error}</p>}
    </Modal>
  );
}
