import { useEffect, useState } from 'react';
import api, { errorMessage } from '../api/client';
import { LIMIT } from '../utils/limits';
import Sheet from './Sheet';

const MAX = 5;
const same = (a, b) => a.toLowerCase() === b.toLowerCase();

/** 내가 가져갈 게임 적기: 보유 게임에서 고르기 + 직접 입력, 최대 5개 */
export default function BringGamesSheet({ date, mine, onClose, onSaved }) {
  const [picked, setPicked] = useState(mine);
  const [owned, setOwned] = useState([]);
  const [input, setInput] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api.get('/me/games').then((r) => setOwned(r.data)).catch(() => setOwned([]));
  }, []);

  const has = (name) => picked.some((p) => same(p, name));
  const toggle = (name) => {
    setError('');
    if (has(name)) setPicked(picked.filter((p) => !same(p, name)));
    else if (picked.length >= MAX) setError(`${MAX}개까지 고를 수 있어요`);
    else setPicked([...picked, name]);
  };
  const add = (e) => {
    e.preventDefault();
    const name = input.trim();
    if (!name) return;
    if (has(name)) {
      setError('이미 고른 게임이에요');
      return;
    }
    if (picked.length >= MAX) {
      setError(`${MAX}개까지 고를 수 있어요`);
      return;
    }
    setPicked([...picked, name]);
    setInput('');
    setError('');
  };
  const save = async () => {
    setBusy(true);
    setError('');
    try {
      const { data } = await api.put(`/official/${date}/games`, { games: picked });
      onSaved(data);
      onClose();
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  };

  // 보유 게임에 없는, 직접 적은 게임도 칩으로 보여줌
  const extra = picked.filter((p) => !owned.some((o) => same(o, p)));

  return (
    <Sheet title="내가 가져갈 게임" onClose={onClose}
      footer={<button className="btn btn-primary btn-block" onClick={save} disabled={busy}>저장</button>}>
      <p className="bring-count"><b>{picked.length}</b> / {MAX}개</p>
      {owned.length > 0 && (
        <>
          <p className="bring-label">내 보유 게임에서 고르기</p>
          <div className="chips">
            {owned.map((g) => (
              <button key={g} type="button" className={`chip${has(g) ? ' on' : ''}`} aria-pressed={has(g)}
                onClick={() => toggle(g)}>{g}</button>
            ))}
          </div>
        </>
      )}
      <p className="bring-label">직접 입력</p>
      <form className="bring-add" onSubmit={add}>
        <input className="input" value={input} maxLength={LIMIT.gameName} placeholder="예: 스플렌더"
          onChange={(e) => { setInput(e.target.value); setError(''); }} />
        <button className="btn" type="submit">추가</button>
      </form>
      {extra.length > 0 && (
        <div className="chips" style={{ marginTop: 10 }}>
          {extra.map((g) => (
            <button key={g} type="button" className="chip on" aria-label={`${g} 빼기`} onClick={() => toggle(g)}>
              {g} ×
            </button>
          ))}
        </div>
      )}
      <p className="hint">참여자 모두가 볼 수 있어요. 알림은 가지 않아요.</p>
      {error && <p className="error">{error}</p>}
    </Sheet>
  );
}
