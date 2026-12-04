import { useState } from 'react';
import api, { errorMessage } from '../api/client';
import RoomInput, { roomValue } from './RoomInput';
import Sheet from './Sheet';

/**
 * 방 번호 수정 (장소는 항상 같아서 방 번호만 관리, 20~33번 중 하나)
 * url: '/meetups/3/room' 또는 '/official/2026-12-06/room'
 */
export default function RoomSheet({ url, room, notice, onClose, onSaved }) {
  const [value, setValue] = useState(room && /^\d+$/.test(room) ? room : '');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const parsed = roomValue(value);

  const save = async (v) => {
    setBusy(true);
    setError('');
    try {
      const { data } = await api.patch(url, { room: v });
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
        <button className="btn btn-primary" onClick={() => save(parsed)} disabled={busy || parsed === null}>저장</button>
      </>}>
      <RoomInput value={value} onChange={setValue} autoFocus />
      <p className="hint">{notice}</p>
      {error && <p className="error">{error}</p>}
    </Sheet>
  );
}
