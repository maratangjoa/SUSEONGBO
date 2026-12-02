import { useEffect, useState } from 'react';
import api, { errorMessage } from '../api/client';
import { ROLE_LABEL, ageOf, personLabel } from '../utils/format';
import GameChips from './GameChips';
import Modal from './Modal';
import './ProfileModals.css';

/** 회원 프로필 보기 (비공개 회원은 추가 정보 숨김) */
export default function ProfileViewModal({ memberId, onClose }) {
  const [p, setP] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get(`/members/${memberId}/profile`).then((r) => setP(r.data)).catch((e) => setError(errorMessage(e)));
  }, [memberId]);

  return (
    <Modal title="프로필" onClose={onClose} footer={<button className="btn" onClick={onClose}>닫기</button>}>
      {error && <p className="error-text">{error}</p>}
      {!p && !error && <div className="loading">불러오는 중…</div>}
      {p && (
        <>
          <div className="pv-head">
            <b className="pv-name">{personLabel(p)}</b>
            {p.role !== 'MEMBER' && <span className="badge badge-purple">{ROLE_LABEL[p.role]}</span>}
          </div>
          <p className="muted" style={{ marginTop: 4 }}>{ageOf(p.birthYear)}세</p>
          {p.preferredGames === null ? (
            <div className="pv-private">🔒 추가 정보를 공개하지 않은 회원이에요.</div>
          ) : (
            <>
              <span className="label pv-label">선호 게임 종류</span>
              {p.preferredGames.length ? <GameChips codes={p.preferredGames} small /> : <p className="muted">-</p>}
              <span className="label pv-label">기타 사항</span>
              <p className="pv-bio">{p.bio || '-'}</p>
            </>
          )}
        </>
      )}
    </Modal>
  );
}
