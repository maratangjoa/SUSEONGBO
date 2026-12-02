import { GAME_OPTIONS, gameLabel } from '../utils/format';
import './GameChips.css';

/** 선호 게임 칩. onToggle 이 있으면 선택용, 없으면 표시용 */
export default function GameChips({ codes = [], onToggle, small = false }) {
  if (!onToggle) {
    return (
      <div className="game-chips">
        {codes.map((c) => (
          <span key={c} className={`game-chip game-${c.toLowerCase()} on ${small ? 'small' : ''}`}>{gameLabel(c)}</span>
        ))}
      </div>
    );
  }
  return (
    <div className="game-chips">
      {GAME_OPTIONS.map((g) => (
        <button type="button" key={g.code} onClick={() => onToggle(g.code)}
          className={`game-chip game-${g.code.toLowerCase()} ${codes.includes(g.code) ? 'on' : ''}`}>
          {g.label}
        </button>
      ))}
    </div>
  );
}
