import { LIMIT } from '../utils/limits';
import { ROOM_MAX, ROOM_MIN, parseRoom, roomText } from '../utils/format';
import './RoomInput.css';

/** 방 번호 직접 입력: 한 개, 20~33번. 범위 밖이면 저장할 수 없음 */
export default function RoomInput({ value, onChange, autoFocus }) {
  const { room, error } = parseRoom(value);

  return (
    <div className="field room-input">
      <label htmlFor="room">방 번호</label>
      <div className="room-row">
        <input id="room" className="input" inputMode="numeric" value={value} maxLength={LIMIT.room} autoFocus={autoFocus}
          placeholder={`${ROOM_MIN}~${ROOM_MAX}`} onChange={(e) => onChange(e.target.value.replace(/[^\d]/g, ''))} />
        <span className="room-unit">번</span>
      </div>
      <div className="room-tags" aria-live="polite">
        {error && <span className="room-error">{error}</span>}
        {!error && room === '' && <span className="room-empty">비워 두면 '방 미정'</span>}
        {!error && room && <span className="room-tag">{roomText(room)}</span>}
      </div>
      <p className="hint">수성보 방은 {ROOM_MIN}~{ROOM_MAX}번이에요. 방은 하나만 정할 수 있어요.</p>
    </div>
  );
}

/** 저장 전에 쓸 값: 올바르면 "28" / 비었으면 "" / 잘못되면 null */
export const roomValue = (value) => {
  const { room, error } = parseRoom(value);
  return error ? null : room;
};
