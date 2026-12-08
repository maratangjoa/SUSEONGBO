import GameChips from '../components/GameChips';
import { LIMIT } from '../utils/limits';

/** 회원가입·프로필 수정 공통: 이름 / 연생 2자리 / 성별 / 좋아하는 게임 */
export default function ProfileFields({ form, setForm, nameLocked = false }) {
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const toggle = (code) => setForm({
    ...form,
    preferredGames: form.preferredGames.includes(code)
      ? form.preferredGames.filter((x) => x !== code) : [...form.preferredGames, code],
  });
  return (
    <>
      <div className="field">
        <label>모임에서 쓸 이름</label>
        <input className="input" value={form.name} onChange={set('name')} maxLength={LIMIT.name} placeholder="예: 지우A"
          disabled={nameLocked} />
        <p className="hint">{nameLocked ? '이름은 방장만 바꿀 수 있어요. 바꾸고 싶다면 방장에게 말해 주세요.' : '8자까지 쓸 수 있어요. 같은 이름이 있으면 지우A, 지우B 처럼 구분해 주세요.'}</p>
      </div>
      <div className="two">
        <div className="field">
          <label>연생 (뒤 2자리)</label>
          <input className="input" inputMode="numeric" maxLength={2} placeholder="예: 98" value={form.birthYear}
            onChange={(e) => setForm({ ...form, birthYear: e.target.value.replace(/\D/g, '') })} />
        </div>
        <div className="field">
          <span className="label">성별</span>
          <div className="chips">
            {[['M', '남'], ['F', '여']].map(([v, l]) => (
              <button type="button" key={v} className={`chip ${form.gender === v ? 'on' : ''}`} style={{ flex: 1 }}
                onClick={() => setForm({ ...form, gender: v })}>{l}</button>
            ))}
          </div>
        </div>
      </div>
      <div className="field">
        <span className="label">좋아하는 게임 (여러 개 가능)</span>
        <GameChips codes={form.preferredGames} onToggle={toggle} />
      </div>
    </>
  );
}

export const profilePayload = (form) => ({
  birthYear: form.birthYear === '' ? null : Number(form.birthYear),
  gender: form.gender,
  preferredGames: form.preferredGames,
});
