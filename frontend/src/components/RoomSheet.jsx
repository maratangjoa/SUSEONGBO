import { useState } from 'react';
import api, { errorMessage } from '../api/client';
import { roomText } from '../utils/format';
import Sheet from './Sheet';

const QUICK = ['1', '2', '3', '4', '5', '6'];

/**
 * 방 번호만 빠르게 수정 (장소는 항상 같아서 방 번호만 관리)
 * url: '/meetups/3/room' 또는 '/official-schedules/5/room'
 */
export default function RoomSheet({ url, room, notice, onClose, onSaved }) {
  const [value, setValue] = useState(room || '');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const save = async (v) => {
    setBusy(true);
    setError('');
    try {
      const { data } = await api.patch(url, { room: v.trim() });
      onSaved?.(data);
      onClose();
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  };

  return (
    <Sheet title="방 번호" onClose={onClose}
      footer={<>
        <button className="btn" onClick={() => save('')} disabled={busy}>미정으로</button>
        <button className="btn btn-primary" onClick={() => save(value)} disabled={busy}>저장</button>
      </>}>
      <div className="chips" style={{ marginBottom: 14 }}>
        {QUICK.map((n) => (
          <button key={n} type="button" className={`chip ${value === n ? 'on' : ''}`} onClick={() => setValue(n)}>{n}번</button>
        ))}
      </div>
      <div className="field">
        <label>직접 입력</label>
        <input className="input" maxLength={30} value={value} placeholder="예: 3 또는 큰 방" onChange={(e) => setValue(e.target.value)} />
        <p className="hint">미리보기: {roomText(value)}</p>
      </div>
      <p className="hint">{notice}</p>
      {error && <p className="error">{error}</p>}
    </Sheet>
  );
}
