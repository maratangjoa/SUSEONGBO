import { useState } from 'react';
import api, { errorMessage } from '../api/client';
import ProfileFields, { profilePayload } from '../pages/ProfileFields';
import { twoDigitYear } from '../utils/format';
import Modal from './Modal';
import './ProfileModals.css';

const BIO_MAX = 100;

/** 내 프로필 수정 (참고 화면 기준) */
export default function ProfileEditModal({ member, onClose, onSaved }) {
  const [form, setForm] = useState({
    name: member.name,
    birthYear: twoDigitYear(member.birthYear),
    gender: member.gender,
    preferredGames: member.preferredGames,
    bio: member.bio || '',
    profilePublic: member.profilePublic,
  });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const save = async () => {
    setError('');
    if (!/^\d{2}$/.test(form.birthYear)) return setError('출생연도 뒤 2자리를 입력해 주세요. (예: 98)');
    if (!form.gender) return setError('성별을 선택해 주세요.');
    setBusy(true);
    try {
      const { data } = await api.put('/me', {
        ...profilePayload(form),
        bio: form.bio.trim(),
        profilePublic: form.profilePublic,
      });
      onSaved(data);
      onClose();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal
      title="내 프로필 수정"
      onClose={onClose}
      footer={
        <>
          <button className="btn btn-primary" onClick={save} disabled={busy}>저장</button>
          <button className="btn" onClick={onClose}>취소</button>
        </>
      }
    >
      <ProfileFields form={form} setForm={setForm} nameReadOnly />

      <div className="field">
        <div className="bio-head">
          <span className="label">기타 사항</span>
          <span className="bio-count">{form.bio.length} / {BIO_MAX}자</span>
        </div>
        <textarea className="textarea" maxLength={BIO_MAX} placeholder="보드게임과 관련된 정보만 작성해 주세요"
          value={form.bio} onChange={(e) => setForm({ ...form, bio: e.target.value })} />
      </div>

      <label className="public-box">
        <input type="checkbox" checked={form.profilePublic}
          onChange={(e) => setForm({ ...form, profilePublic: e.target.checked })} />
        <span>
          <b>다른 모임원에게 내 프로필 추가 정보 공개</b>
          <span className="public-desc">
            선호 게임 종류와 기타 사항은 기본 공개됩니다. 체크를 해제하고 저장하면 다른 회원에게 추가 정보를 비공개로 전환합니다.
          </span>
        </span>
      </label>

      {error && <p className="error-text">{error}</p>}
    </Modal>
  );
}
