import './GuestEditor.css';

const EMPTY = { name: '', birthYear: '', gender: '' };

/** 게스트 동반 입력 (이름/출생연도/성별) */
export default function GuestEditor({ guests, onChange, max = 5 }) {
  const update = (i, key, value) => onChange(guests.map((g, idx) => (idx === i ? { ...g, [key]: value } : g)));
  const remove = (i) => onChange(guests.filter((_, idx) => idx !== i));
  const add = () => guests.length < max && onChange([...guests, { ...EMPTY }]);

  return (
    <div className="guest-editor">
      {guests.map((g, i) => (
        <div className="guest-row" key={i}>
          <input className="input" placeholder="게스트 이름" value={g.name} maxLength={20}
            onChange={(e) => update(i, 'name', e.target.value)} />
          <input className="input guest-year" placeholder="연생(2자리)" inputMode="numeric" value={g.birthYear ?? ''}
            maxLength={2} onChange={(e) => update(i, 'birthYear', e.target.value.replace(/\D/g, ''))} />
          <select className="select guest-gender" value={g.gender ?? ''} onChange={(e) => update(i, 'gender', e.target.value)}>
            <option value="">성별</option>
            <option value="M">남</option>
            <option value="F">여</option>
          </select>
          <button type="button" className="guest-remove" onClick={() => remove(i)} aria-label="삭제">✕</button>
        </div>
      ))}
      {guests.length < max && (
        <button type="button" className="btn btn-small" onClick={add}>+ 게스트 추가</button>
      )}
    </div>
  );
}

/** 서버로 보낼 형태로 정리 (빈 이름 제외) */
export const cleanGuests = (guests) =>
  guests
    .filter((g) => g.name.trim())
    .map((g) => ({
      name: g.name.trim(),
      birthYear: g.birthYear ? Number(g.birthYear) : null,
      gender: g.gender || null,
    }));
