import { useCallback, useEffect, useState } from 'react';
import api, { errorMessage } from '../api/client';
import { personLabel } from '../utils/format';
import BringGamesSheet from './BringGamesSheet';
import Icon from './Icon';
import './BringGames.css';

/**
 * 공식일정 '오늘 가져오는 게임' 모아보기
 * - 게임별로 묶어서 누가 가져오는지 보여줌 (여러 명이 가져오는 게임이 위로)
 * - 기본은 접힘: 제목줄(게임 수)만 보이고 누르면 펼침
 * - 그날 참여자만 '내가 가져갈 게임' 을 적을 수 있음 (최대 5개, 알림 없음)
 * refreshKey: 참여/취소 후 다시 불러오기용
 */
export default function BringGames({ date, refreshKey }) {
  const [data, setData] = useState(null);
  const [open, setOpen] = useState(false);
  const [expanded, setExpanded] = useState(false); // 기본 접힘 (상태 기억 안 함)
  const [error, setError] = useState('');

  const load = useCallback(() => {
    api.get(`/official/${date}/games`).then((r) => setData(r.data)).catch((e) => setError(errorMessage(e)));
  }, [date]);

  useEffect(() => {
    setData(null);
    setExpanded(false);
    load();
  }, [load, refreshKey]);

  if (!data) return error ? <p className="error">{error}</p> : null;
  const { games, mine, canEdit } = data;
  if (!games.length && !canEdit) return null;

  return (
    <div className="bring">
      <div className="bring-head">
        <button className="bring-toggle" onClick={() => setExpanded(!expanded)}>
          <Icon name="dice" size={16} /> 오늘 가져오는 게임 <em>{games.length}</em>
          <span className={`bring-arrow${expanded ? ' open' : ''}`}><Icon name="right" size={14} /></span>
        </button>
        {canEdit && (
          <button className="bring-edit" onClick={() => setOpen(true)}>
            {mine.length ? '수정' : '내 게임 적기'}
          </button>
        )}
      </div>
      {expanded && (games.length === 0 ? (
        <p className="bring-empty">아직 적은 사람이 없어요</p>
      ) : (
        <ul className="bring-list">
          {games.map((g) => (
            <li key={g.name}>
              <span className="bring-name">{g.name}</span>
              <span className="bring-who">
                {g.bringers.length > 1 && <b>{g.bringers.length}명</b>}
                {g.bringers.map(personLabel).join(', ')}
              </span>
            </li>
          ))}
        </ul>
      ))}
      {open && <BringGamesSheet date={date} mine={mine} onClose={() => setOpen(false)} onSaved={setData} />}
    </div>
  );
}
