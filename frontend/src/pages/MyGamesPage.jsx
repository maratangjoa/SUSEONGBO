import { useEffect, useState } from 'react';
import api, { errorMessage } from '../api/client';
import { LIMIT } from '../utils/limits';
import './GamePages.css';

/** 보유 보드게임: 프로필을 공개하면 다른 회원도 볼 수 있어요 */
export default function MyGamesPage() {
  const [games, setGames] = useState(null);
  const [input, setInput] = useState('');
  const [msg, setMsg] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/me/games').then((r) => setGames(r.data)).catch((e) => setError(errorMessage(e)));
  }, []);

  const save = async (next) => {
    setError('');
    try {
      const r = await api.put('/me/games', { games: next });
      setGames(r.data);
      setMsg('저장했어요');
      setTimeout(() => setMsg(''), 1500);
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  const add = (e) => {
    e.preventDefault();
    const name = input.trim();
    if (!name) return;
    if (games.some((g) => g.toLowerCase() === name.toLowerCase())) {
      setError('이미 있는 게임이에요');
      return;
    }
    if (games.length >= 100) {
      setError('최대 100개까지 등록할 수 있어요');
      return;
    }
    setInput('');
    save([...games, name]);
  };

  if (!games) return error ? <p className="error">{error}</p> : <div className="loading">불러오는 중…</div>;

  return (
    <>
      <h1 className="page-title">보유 보드게임</h1>
      <p className="tiny" style={{ margin: '0 4px 10px' }}>프로필 '추가 정보 공개'를 켜면 회원 명단에서 다른 회원도 볼 수 있어요.</p>
      <form className="game-add" onSubmit={add}>
        <input className="input" value={input} maxLength={LIMIT.gameName} placeholder="예: 스플렌더"
          onChange={(e) => { setInput(e.target.value); setError(''); }} />
        <button className="btn btn-primary" type="submit">추가</button>
      </form>
      {error && <p className="error">{error}</p>}
      {msg && <p className="tiny ok">{msg}</p>}
      <section className="panel">
        {games.length === 0 && <div className="empty">아직 등록한 게임이 없어요</div>}
        <div className="owned-games" style={{ padding: games.length ? 12 : 0 }}>
          {games.map((g) => (
            <span key={g} className="game-pill">
              {g}
              <button aria-label={`${g} 삭제`} onClick={() => save(games.filter((x) => x !== g))}>×</button>
            </span>
          ))}
        </div>
      </section>
      <p className="tiny" style={{ margin: 10 }}>{games.length} / 100개</p>
    </>
  );
}
