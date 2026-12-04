import { parseRooms } from '../utils/format';
import './RoomInput.css';

// 수성보 방 번호 범위 (벗어나면 경고만, 저장은 가능)
const ROOM_MIN = 20;
const ROOM_MAX = 33;

/**
 * 방 번호 직접 입력. 여러 방은 쉼표나 띄어쓰기로 구분 (예: 28, 29, 30)
 * 입력한 방이 아래에 하나씩 표시돼서 제대로 들어갔는지 바로 확인할 수 있다.
 */
export default function RoomInput({ value, onChange, autoFocus }) {
  const rooms = parseRooms(value);
  const outOfRange = rooms?.some((r) => Number(r) < ROOM_MIN || Number(r) > ROOM_MAX);

  return (
    <div className="field room-input">
      <label htmlFor="room">방 번호</label>
      <input id="room" className="input" value={value} maxLength={40} autoFocus={autoFocus}
        placeholder="예: 28 또는 28, 29, 30" onChange={(e) => onChange(e.target.value)} />
      <div className="room-tags" aria-live="polite">
        {rooms === null && <span className="room-error">숫자만 입력해 주세요 (예: 28, 29, 30)</span>}
        {rooms?.length === 0 && <span className="room-empty">비워 두면 '방 미정'</span>}
        {rooms?.map((r) => <span key={r} className="room-tag">{r}번</span>)}
      </div>
      <p className="hint">여러 방은 쉼표(,)나 띄어쓰기로 구분해요. 수성보 방은 {ROOM_MIN}~{ROOM_MAX}번이에요.</p>
      {outOfRange && <p className="room-warn">{ROOM_MIN}~{ROOM_MAX}번이 아닌 번호가 있어요. 맞는지 확인해 주세요.</p>}
    </div>
  );
}

/** 저장 전에 쓸 값: 올바르면 "28,29,30" / 비었으면 "" / 잘못되면 null */
export const roomValue = (value) => {
  const rooms = parseRooms(value);
  return rooms === null ? null : rooms.join(',');
};
