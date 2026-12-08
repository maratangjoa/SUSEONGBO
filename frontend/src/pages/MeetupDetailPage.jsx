import { useCallback, useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import Avatar from '../components/Avatar';
import Icon from '../components/Icon';
import ProfileSheet from '../components/ProfileSheet';
import RoomSheet from '../components/RoomSheet';
import { CATEGORY_COLOR, formatDate, personLabel, roomText, timeRange } from '../utils/format';
import './MeetupDetailPage.css';
import AttendanceReport from '../components/AttendanceReport';
import { LIMIT } from '../utils/limits';

const EMPTY_GUEST = { name: '', birthYear: '', gender: '' };

export default function MeetupDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { member: me, isManager } = useAuth();
  const [m, setM] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [guest, setGuest] = useState(null);
  const [profileId, setProfileId] = useState(null);
  const [menu, setMenu] = useState(false);
  const [roomOpen, setRoomOpen] = useState(false);

  const load = useCallback(() => {
    api.get(`/meetups/${id}`).then((r) => setM(r.data)).catch((e) => setError(errorMessage(e)));
  }, [id]);
  useEffect(load, [load]);

  /** 서버 요청 공통 처리: 최신 일정으로 화면 갱신 */
  const run = async (fn, confirmMsg) => {
    if (confirmMsg && !window.confirm(confirmMsg)) return;
    setBusy(true);
    setError('');
    setMenu(false);
    try {
      const data = await fn();
      if (data) setM(data);
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  if (!m) return error ? <p className="error">{error}</p> : <div className="loading">불러오는 중…</div>;

  const color = CATEGORY_COLOR[m.category];
  const canManage = m.mine || isManager;
  const pct = Math.min(100, Math.round((m.participantCount / m.capacity) * 100));

  const join = () => run(async () => (await api.post(`/meetups/${id}/join`)).data);
  const leave = () => run(async () => (await api.delete(`/meetups/${id}/join`)).data,
    m.myStatus === 'PENDING' ? '참여 신청을 취소할까요?' : '참여를 취소할까요? 내 게스트도 함께 취소돼요.');
  const toggleClose = () => run(async () =>
    (await api.patch(`/meetups/${id}/status`, { status: m.status === 'OPEN' ? 'CLOSED' : 'OPEN' })).data);
  const remove = () => run(async () => {
    await api.delete(`/meetups/${id}`);
    navigate('/meetups', { replace: true });
    return null;
  }, '이 벙을 삭제할까요? 확정 참여자에게 취소 알림이 가요.');
  const decide = (pid, action) => run(async () =>
    (await api.patch(`/meetups/${id}/participants/${pid}/${action}`)).data, action === 'reject' ? '이 신청을 거절할까요?' : null);
  const addGuest = () => {
    if (!guest.name.trim()) return setError('게스트 이름을 입력해 주세요.');
    return run(async () => {
      const { data } = await api.post(`/meetups/${id}/guests`, {
        name: guest.name.trim(), birthYear: guest.birthYear ? Number(guest.birthYear) : null, gender: guest.gender || null,
      });
      setGuest(null);
      return data;
    });
  };

  const person = (p, pending) => (
    <li key={p.id} className={`who ${p.guest ? 'guest' : ''}`}>
      {p.guest ? <span className="who-guest">↳</span> : <Avatar name={p.name} size="sm" />}
      <button className="who-name" disabled={p.guest} onClick={() => setProfileId(p.memberId)}>
        <b>{personLabel(p)}</b>
        {p.host && <span className="who-host"><Icon name="crown" size={13} /> 주최</span>}
        {p.guest && <small>{p.inviterName}님의 게스트</small>}
      </button>
      {pending && canManage && (
        <span className="who-actions">
          <button className="round ok" disabled={busy} onClick={() => decide(p.id, 'approve')} aria-label="승인"><Icon name="check" size={18} /></button>
          <button className="round no" disabled={busy} onClick={() => decide(p.id, 'reject')} aria-label="거절"><Icon name="x" size={18} /></button>
        </span>
      )}
    </li>
  );

  return (
    <>
      <section className="md-hero" style={{ background: color }}>
        <div className="between">
          <span className="md-cat">{m.categoryLabel}{m.gmName && ` · GM ${m.gmName}`}</span>
          <span className="md-state">{m.recruiting ? '모집 중' : '마감'}</span>
        </div>
        <h1>{m.title}</h1>
        <div className="md-cap">
          <div className="md-bar"><span style={{ width: `${pct}%` }} /></div>
          <b>{m.participantCount}/{m.capacity}명</b>
        </div>
      </section>

      <section className="panel md-info">
        <p><Icon name="calendar" size={18} /> {formatDate(m.date)}</p>
        <p><Icon name="clock" size={18} /> {timeRange(m.startTime, m.endTime)}</p>
        <p className="md-room">
          <Icon name="door" size={18} /> <span className={m.room ? '' : 'md-room-none'}>{roomText(m.room)}</span>
          {canManage && <button className="md-room-edit" onClick={() => setRoomOpen(true)}><Icon name="edit" size={14} /> 방 번호 수정</button>}
        </p>
        <p><Icon name="crown" size={18} /> {personLabel(m.host)} 주최 · 남은 자리 {m.remaining}명</p>
        {m.description && <div className="md-desc">{m.description}</div>}
      </section>

      {error && <p className="error">{error}</p>}

      <div className="section-head"><h2>함께하는 사람 {m.participantCount}</h2>
        {m.myStatus === 'CONFIRMED' && m.status === 'OPEN' && !guest && (
          <button onClick={() => setGuest({ ...EMPTY_GUEST })}><Icon name="plus" size={14} /> 게스트</button>
        )}
      </div>
      <section className="panel">
        <ul className="who-list">{m.participants.map((p) => person(p, false))}</ul>
        {guest && (
          <div className="md-guest">
            <input className="input" placeholder="게스트 이름" maxLength={LIMIT.guestName} value={guest.name}
              onChange={(e) => setGuest({ ...guest, name: e.target.value })} />
            <input className="input" placeholder="연생" inputMode="numeric" maxLength={2} value={guest.birthYear}
              onChange={(e) => setGuest({ ...guest, birthYear: e.target.value.replace(/\D/g, '') })} />
            <select className="select" value={guest.gender} onChange={(e) => setGuest({ ...guest, gender: e.target.value })}>
              <option value="">성별</option><option value="M">남</option><option value="F">여</option>
            </select>
            <div className="row" style={{ gridColumn: '1 / -1', justifyContent: 'flex-end' }}>
              <span className="tiny" style={{ marginRight: 'auto' }}>{m.mine ? '바로 확정돼요' : '주최자가 승인하면 확정돼요'}</span>
              <button className="btn btn-sm" onClick={() => setGuest(null)}>취소</button>
              <button className="btn btn-sm btn-primary" onClick={addGuest} disabled={busy}>추가</button>
            </div>
          </div>
        )}
      </section>

      <div className="section-head"><h2>승인 기다리는 중 {m.pendingCount}</h2></div>
      <section className="panel">
        {m.pending.length === 0
          ? <p className="muted" style={{ textAlign: 'center', padding: '6px 0' }}>기다리는 신청이 없어요</p>
          : <ul className="who-list">{m.pending.map((p) => person(p, true))}</ul>}
      </section>
      <p className="tiny" style={{ margin: '10px 4px 0' }}>주최자는 자동으로 참여자에 포함돼요. 정원은 확정 인원 기준이에요.</p>
      <AttendanceReport type="MEETUP" refKey={m.id} />
      <div style={{ height: 80 }} />

      <div className="actionbar">
        {canManage && (
          <div className="md-more">
            <button className="btn" onClick={() => setMenu(!menu)} aria-label="관리"><Icon name="more" /></button>
            {menu && (
              <div className="md-menu">
                <button onClick={() => navigate(`/meetups/${m.id}/edit`)}><Icon name="edit" size={18} /> 수정</button>
                <button onClick={toggleClose}><Icon name="lock" size={18} /> {m.status === 'OPEN' ? '모집 마감' : '모집 다시 열기'}</button>
                <button className="danger" onClick={remove}><Icon name="trash" size={18} /> 삭제</button>
              </div>
            )}
          </div>
        )}
        {m.mine ? (
          <button className="btn btn-ink grow" onClick={toggleClose} disabled={busy}>{m.status === 'OPEN' ? '모집 마감하기' : '모집 다시 열기'}</button>
        ) : m.myStatus === 'NONE' ? (
          <button className="btn btn-primary grow" onClick={join} disabled={busy || !m.recruiting}>{m.recruiting ? '참여 신청하기' : '모집이 마감됐어요'}</button>
        ) : m.myStatus === 'PENDING' ? (
          <button className="btn grow" onClick={leave} disabled={busy}>승인 대기 중 · 신청 취소</button>
        ) : (
          <button className="btn btn-danger grow" onClick={leave} disabled={busy}>참여 취소</button>
        )}
      </div>

      {profileId && <ProfileSheet memberId={profileId} onClose={() => setProfileId(null)} />}
      {roomOpen && (
        <RoomSheet url={`/meetups/${m.id}/room`} room={m.room} onClose={() => setRoomOpen(false)} onSaved={setM}
          notice="저장하면 참여 확정된 사람에게 알림이 가요." />
      )}
    </>
  );
}
