import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { formatDate, meetupTitle, personLabel, timeRange } from '../utils/format';
import Modal from './Modal';
import ProfileViewModal from './ProfileViewModal';
import './MeetupDetail.css';

const EMPTY_GUEST = { name: '', birthYear: '', gender: '' };

/** 일정 상세 내용 (모달·페이지 공통) */
export function MeetupDetailView({ id, onChanged, onDeleted }) {
  const navigate = useNavigate();
  const { member: me, isManager } = useAuth();
  const [m, setM] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [guest, setGuest] = useState(null); // 게스트 추가 입력 중이면 객체
  const [profileId, setProfileId] = useState(null);

  const load = useCallback(() => {
    api.get(`/meetups/${id}`).then((r) => setM(r.data)).catch((e) => setError(errorMessage(e)));
  }, [id]);

  useEffect(load, [load]);

  // 서버 호출 공통 처리: 응답으로 받은 최신 일정으로 화면 갱신
  const run = async (fn, confirmMsg) => {
    if (confirmMsg && !window.confirm(confirmMsg)) return;
    setBusy(true);
    setError('');
    try {
      const data = await fn();
      if (data) setM(data);
      onChanged?.();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  if (!m) return error ? <p className="error-text">{error}</p> : <div className="loading">불러오는 중…</div>;

  const canManage = m.mine || isManager;
  const join = () => run(async () => (await api.post(`/meetups/${id}/join`)).data);
  const leave = () =>
    run(async () => (await api.delete(`/meetups/${id}/join`)).data,
      m.myStatus === 'PENDING' ? '참여 신청을 취소할까요?' : '참여를 취소할까요? (내 게스트도 함께 취소됩니다)');
  const toggleClose = () =>
    run(async () => (await api.patch(`/meetups/${id}/status`, { status: m.status === 'OPEN' ? 'CLOSED' : 'OPEN' })).data);
  const remove = () =>
    run(async () => {
      await api.delete(`/meetups/${id}`);
      onDeleted?.();
      return null;
    }, '이 일정을 삭제할까요? 참여 정보도 모두 삭제됩니다.');
  const decide = (pid, action) =>
    run(async () => (await api.patch(`/meetups/${id}/participants/${pid}/${action}`)).data,
      action === 'reject' ? '이 신청을 거절할까요?' : null);
  const saveGuest = () => {
    if (!guest.name.trim()) return setError('게스트 이름을 입력해 주세요.');
    run(async () => {
      const { data } = await api.post(`/meetups/${id}/guests`, {
        name: guest.name.trim(),
        birthYear: guest.birthYear ? Number(guest.birthYear) : null,
        gender: guest.gender || null,
      });
      setGuest(null);
      return data;
    });
  };

  const renderPerson = (p, pendingList) => {
    const isMe = !p.guest && p.memberId === me.id;
    return (
      <div key={p.id} className={`md-person ${p.guest ? 'guest' : ''}`}>
        <div className="md-person-main">
          <span className="md-person-name">
            {p.host && <span className="md-star">⭐</span>}
            {p.guest && <span className="md-guest-mark">└</span>}
            {personLabel(p)}
            {p.host && ' (주최자)'}
            {p.guest && <span className="md-sub"> 게스트 · {p.inviterName}</span>}
          </span>
          {!pendingList && isMe && m.status === 'OPEN' && !guest && (
            <button className="btn btn-small" onClick={() => setGuest({ ...EMPTY_GUEST })}>게스트 추가</button>
          )}
        </div>
        <div className="md-person-actions">
          {pendingList && canManage && (
            <>
              <button className="btn btn-small btn-green" disabled={busy} onClick={() => decide(p.id, 'approve')}>승인</button>
              <button className="btn btn-small btn-danger" disabled={busy} onClick={() => decide(p.id, 'reject')}>거절</button>
            </>
          )}
          {!p.guest && (
            <button className="btn btn-small" onClick={() => setProfileId(p.memberId)}>프로필 보기</button>
          )}
        </div>
      </div>
    );
  };

  return (
    <div className="md">
      <h2 className="md-title">{meetupTitle(m)}</h2>
      <div className="md-badges">
        {m.recruiting ? <span className="badge badge-green">모집 중</span> : <span className="badge badge-gray">모집 마감</span>}
        {m.mine && <span className="badge badge-blue">내가 만든 일정</span>}
        {!m.mine && m.myStatus === 'CONFIRMED' && <span className="badge badge-orange">참여 확정</span>}
        {m.myStatus === 'PENDING' && <span className="badge badge-orange">승인 대기</span>}
      </div>

      <dl className="md-info">
        <div><dt>날짜</dt><dd>{formatDate(m.date)}</dd></div>
        <div><dt>시간</dt><dd>{timeRange(m.startTime, m.endTime)}</dd></div>
        <div><dt>주최자</dt><dd>{personLabel(m.host)}</dd></div>
        <div><dt>인원</dt><dd>{m.participantCount}/{m.capacity}명 (잔여 {m.remaining}명)</dd></div>
        {m.location && <div><dt>장소</dt><dd>{m.location}</dd></div>}
      </dl>

      {m.description && <blockquote className="md-desc">{m.description}</blockquote>}
      <p className="md-note">주최자는 자동으로 참여자에 포함됩니다.</p>

      {canManage && (
        <div className="md-actions">
          <button className="btn" onClick={() => navigate(`/meetups/${m.id}/edit`)}>일정 수정</button>
          <button className="btn btn-dark" onClick={toggleClose} disabled={busy}>
            {m.status === 'OPEN' ? '모집 마감' : '모집 재개'}
          </button>
          <button className="btn btn-danger" onClick={remove} disabled={busy}>일정 삭제</button>
        </div>
      )}

      {!m.mine && (
        <div className="md-actions">
          {m.myStatus === 'NONE' && m.recruiting && (
            <button className="btn btn-primary btn-block" onClick={join} disabled={busy}>참여 신청</button>
          )}
          {m.myStatus === 'PENDING' && (
            <button className="btn btn-block" onClick={leave} disabled={busy}>신청 취소</button>
          )}
          {m.myStatus === 'CONFIRMED' && (
            <button className="btn btn-danger btn-block" onClick={leave} disabled={busy}>참여 취소</button>
          )}
        </div>
      )}

      {error && <p className="error-text">{error}</p>}

      <div className="md-section-head">
        <h3>확정된 참여자</h3>
        <span className="badge badge-green">주최자 포함 {m.participantCount}명</span>
      </div>
      <div className="md-box">
        {m.participants.map((p) => renderPerson(p, false))}
        {guest && (
          <div className="md-guest-form">
            <input className="input" placeholder="게스트 이름" maxLength={20} value={guest.name}
              onChange={(e) => setGuest({ ...guest, name: e.target.value })} />
            <input className="input" placeholder="연생(2자리)" inputMode="numeric" maxLength={2} value={guest.birthYear}
              onChange={(e) => setGuest({ ...guest, birthYear: e.target.value.replace(/\D/g, '') })} />
            <select className="select" value={guest.gender} onChange={(e) => setGuest({ ...guest, gender: e.target.value })}>
              <option value="">성별</option>
              <option value="M">남</option>
              <option value="F">여</option>
            </select>
            <div className="md-guest-btns">
              <button className="btn btn-small" onClick={() => setGuest(null)}>취소</button>
              <button className="btn btn-small btn-primary" onClick={saveGuest} disabled={busy}>
                {m.mine ? '추가' : '추가 신청'}
              </button>
            </div>
            {!m.mine && <p className="hint" style={{ gridColumn: '1 / -1' }}>주최자가 승인하면 확정돼요.</p>}
          </div>
        )}
      </div>

      <div className="md-section-head">
        <h3>참여 신청 대기</h3>
        <span className="badge md-badge-wait">{m.pendingCount}명</span>
      </div>
      <div className="md-box">
        {m.pending.length === 0
          ? <p className="md-empty">대기 중인 신청자가 없어요.</p>
          : m.pending.map((p) => renderPerson(p, true))}
      </div>

      {profileId && <ProfileViewModal memberId={profileId} onClose={() => setProfileId(null)} />}
    </div>
  );
}

/** 목록·캘린더에서 띄우는 일정 상세 모달 */
export default function MeetupDetailModal({ id, onClose, onChanged }) {
  return (
    <Modal title="일정 상세" onClose={onClose}>
      <MeetupDetailView id={id} onChanged={onChanged} onDeleted={() => { onChanged?.(); onClose(); }} />
    </Modal>
  );
}
