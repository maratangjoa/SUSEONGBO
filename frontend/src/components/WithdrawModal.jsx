import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { clearSavedLoginId, clearTokens } from '../auth/tokenStore';
import Modal from './Modal';

export default function WithdrawModal({ onClose }) {
  const [password, setPassword] = useState('');
  const [agree, setAgree] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const { setMember } = useAuth();
  const navigate = useNavigate();

  const submit = async () => {
    setBusy(true);
    setError('');
    try {
      const { data } = await api.delete('/me', { data: { password } });
      clearTokens();
      clearSavedLoginId();
      setMember(null);
      alert(data.message);
      navigate('/login', { replace: true });
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  };

  return (
    <Modal
      title="회원 탈퇴"
      onClose={onClose}
      footer={
        <>
          <button className="btn" onClick={onClose}>취소</button>
          <button className="btn btn-danger" onClick={submit} disabled={busy || !agree || !password}>탈퇴하기</button>
        </>
      }
    >
      <ol style={{ margin: '0 0 16px', paddingLeft: 20, lineHeight: 1.8, fontSize: 14 }}>
        <li>앞으로 예정된 참여·신청이 모두 취소됩니다.</li>
        <li>내가 주최한 예정 일정은 취소됩니다.</li>
        <li>지난 참여 기록은 '(탈퇴 회원)'으로 모임 통계에만 남습니다.</li>
        <li>같은 아이디로 다시 가입할 수 있지만, 방장 승인이 다시 필요합니다.</li>
      </ol>
      <div className="field">
        <label>비밀번호 확인</label>
        <input type="password" className="input" autoComplete="current-password" value={password}
          onChange={(e) => setPassword(e.target.value)} />
      </div>
      <label className="check">
        <input type="checkbox" checked={agree} onChange={(e) => setAgree(e.target.checked)} />
        위 내용을 확인했습니다.
      </label>
      {error && <p className="error-text">{error}</p>}
    </Modal>
  );
}
