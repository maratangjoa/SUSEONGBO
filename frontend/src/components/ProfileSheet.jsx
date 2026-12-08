import { useEffect, useState } from 'react';
import api, { errorMessage } from '../api/client';
import { ROLE_LABEL, ageOf, personLabel } from '../utils/format';
import Avatar from './Avatar';
import GameChips from './GameChips';
import Icon from './Icon';
import Sheet from './Sheet';

/** 회원 프로필 보기 (비공개 회원은 추가 정보 숨김) */
export default function ProfileSheet({ memberId, onClose }) {
  const [p, setP] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get(`/members/${memberId}/profile`).then((r) => setP(r.data)).catch((e) => setError(errorMessage(e)));
  }, [memberId]);

  return (
    <Sheet title="프로필" onClose={onClose}>
      {error && <p className="error">{error}</p>}
      {!p && !error && <div className="loading">불러오는 중…</div>}
      {p && (
        <div className="stack">
          <div className="row" style={{ gap: 14 }}>
            <Avatar name={p.name} size="lg" />
            <div>
              <b style={{ fontSize: 20 }}>{personLabel(p)}</b>
              <p className="muted">{ageOf(p.birthYear)}세 · {ROLE_LABEL[p.role]}</p>
            </div>
          </div>
          {p.preferredGames === null ? (
            <div className="panel row" style={{ background: '#f1f2f8', boxShadow: 'none' }}>
              <Icon name="lock" /> <span className="muted">추가 정보를 비공개로 설정한 회원이에요.</span>
            </div>
          ) : (
            <>
              <div>
                <p className="tiny" style={{ marginBottom: 6 }}>좋아하는 게임</p>
                {p.preferredGames.length ? <GameChips codes={p.preferredGames} small /> : <p className="muted">-</p>}
              </div>
              <div>
                <p className="tiny" style={{ marginBottom: 6 }}>한마디</p>
                <p style={{ whiteSpace: 'pre-wrap' }}>{p.bio || '-'}</p>
              </div>
              <div>
                <p className="tiny" style={{ marginBottom: 6 }}>보유 보드게임 {p.ownedGames?.length ? `${p.ownedGames.length}개` : ''}</p>
                {p.ownedGames?.length
                  ? <div className="owned-games">{p.ownedGames.map((g) => <span key={g} className="tag">{g}</span>)}</div>
                  : <p className="muted">-</p>}
              </div>
            </>
          )}
        </div>
      )}
    </Sheet>
  );
}
