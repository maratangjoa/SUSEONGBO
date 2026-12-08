import Icon from './Icon';
import './GuestEditor.css';
import { LIMIT } from '../utils/limits';

const EMPTY = { name: '', birthYear: '', gender: '' };

/** 게스트 입력 (이름 / 연생 2자리 / 성별) */
export default function GuestEditor({ guests, onChange, max = 5 }) {
  const set = (i, k, v) => onChange(guests.map((g, idx) => (idx === i ? { ...g, [k]: v } : g)));
  return (
    <div className="guests">
      {guests.map((g, i) => (
        <div className="guest" key={i}>
          <input className="input" placeholder="게스트 이름" maxLength={LIMIT.guestName} value={g.name}
            onChange={(e) => set(i, 'name', e.target.value)} />
          <input className="input" placeholder="연생" inputMode="numeric" maxLength={2} value={g.birthYear ?? ''}
            onChange={(e) => set(i, 'birthYear', e.target.value.replace(/\D/g, ''))} />
          <select className="select" value={g.gender ?? ''} onChange={(e) => set(i, 'gender', e.target.value)}>
            <option value="">성별</option>
            <option value="M">남</option>
            <option value="F">여</option>
          </select>
          <button type="button" className="icon-btn" onClick={() => onChange(guests.filter((_, idx) => idx !== i))}
            aria-label="삭제"><Icon name="x" size={18} /></button>
        </div>
      ))}
      {guests.length < max && (
        <button type="button" className="btn btn-sm btn-soft" onClick={() => onChange([...guests, { ...EMPTY }])}>
          <Icon name="plus" size={16} /> 게스트
        </button>
      )}
    </div>
  );
}

export const cleanGuests = (guests) =>
  guests.filter((g) => g.name.trim()).map((g) => ({
    name: g.name.trim(),
    birthYear: g.birthYear ? Number(g.birthYear) : null,
    gender: g.gender || null,
  }));
