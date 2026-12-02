import GameChips from '../components/GameChips';

/** 회원가입·프로필 수정 공통 입력칸 (이름 / 출생연도 뒤 2자리 / 성별 / 선호 게임) */
export default function ProfileFields({ form, setForm, nameReadOnly = false }) {
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const toggleGame = (code) =>
    setForm({
      ...form,
      preferredGames: form.preferredGames.includes(code)
        ? form.preferredGames.filter((x) => x !== code)
        : [...form.preferredGames, code],
    });

  return (
    <>
      <div className="field">
        <label>이름</label>
        <input className="input" value={form.name} onChange={set('name')} maxLength={20}
          placeholder="예: 유진A" readOnly={nameReadOnly} disabled={nameReadOnly} />
        <p className="hint">
          {nameReadOnly
            ? '이름은 모임 전체에 표시되어 방장만 바꿀 수 있어요. 변경이 필요하면 방장에게 요청해 주세요.'
            : "같은 이름이 있으면 '유진A', '유진B'처럼 구분해 주세요."}
        </p>
      </div>
      <div className="inline">
        <div className="field">
          <label>출생연도 (뒤 2자리)</label>
          <input className="input" inputMode="numeric" maxLength={2} placeholder="예: 98" value={form.birthYear}
            onChange={(e) => setForm({ ...form, birthYear: e.target.value.replace(/\D/g, '') })} />
        </div>
        <div className="field">
          <label>성별</label>
          <select className="select" value={form.gender} onChange={set('gender')}>
            <option value="">선택</option>
            <option value="M">남</option>
            <option value="F">여</option>
          </select>
        </div>
      </div>
      <div className="field">
        <span className="label">선호 게임 종류 (복수 선택 가능)</span>
        <GameChips codes={form.preferredGames} onToggle={toggleGame} />
      </div>
    </>
  );
}

export const profilePayload = (form) => ({
  birthYear: form.birthYear === '' ? null : Number(form.birthYear),
  gender: form.gender,
  preferredGames: form.preferredGames,
});
