import { GAME_OPTIONS, gameLabel } from '../utils/format';
import './GameChips.css';

const EMOJI = {
  STRATEGY: '♟️', PARTY: '🎉', MAFIA: '🕵️', MURDER: '🔍',
  DEDUCTION: '🧠',
  TRICK_TAKING: '🃏',
  CLIMBING: '🧗',
  DEXTERITY: '🤹',
  ENGINE_BUILDING: '⚙️',
  ROLL_WRITE: '✏️',
  COOP: '🤝',
  SET_COLLECTION: '🧩',
  DRAFTING: '🖐️',
  TILE_PLACEMENT: '🧱',
  AUCTION: '💰',
  DECK_BUILDING: '📚',
  MYSTERY: '🗝️',
  DUNGEON_CRAWLER: '🗡️',
};

/** 선호 게임: onToggle 있으면 선택용, 없으면 표시용 */
export default function GameChips({ codes = [], onToggle, small = false }) {
  const list = onToggle ? GAME_OPTIONS.map((g) => g.code) : codes;
  return (
    <div className="games">
      {list.map((c) => {
        const on = codes.includes(c);
        const Tag = onToggle ? 'button' : 'span';
        return (
          <Tag key={c} type={onToggle ? 'button' : undefined} onClick={onToggle ? () => onToggle(c) : undefined}
            className={`game g-${c.toLowerCase()} ${on ? 'on' : ''} ${small ? 'small' : ''}`}>
            <span>{EMOJI[c]}</span>{gameLabel(c)}
          </Tag>
        );
      })}
    </div>
  );
}
