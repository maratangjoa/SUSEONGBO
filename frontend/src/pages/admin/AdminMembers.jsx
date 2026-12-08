import { useCallback, useEffect, useState } from 'react';
import api, { errorMessage } from '../../api/client';
import { useAuth } from '../../auth/AuthContext';
import Avatar from '../../components/Avatar';
import Icon from '../../components/Icon';
import { ROLE_LABEL, ageOf, deadlineTone, formatShortDate, personLabel, timeAgo } from '../../utils/format';
import { LIMIT } from '../../utils/limits';
import Sheet from '../../components/Sheet';
import AdminTabs from './AdminTabs';

const STATUS = [
  { key: 'ACTIVE', label: '활동' },
  { key: 'PENDING', label: '가입 대기' },
  { key: 'DORMANT', label: '휴면' },
  { key: 'FORMER', label: '이전 회원' },
];
const FORMER_TAG = { WITHDRAWN: 'water', BANNED: 'danger', REJECTED: 'lotus' };

export default function AdminMembers() {
  const { member: me, isOwner } = useAuth();
  const [status, setStatus] = useState('ACTIVE');
  const [list, setList] = useState(null);
  const [q, setQ] = useState('');
  const [open, setOpen] = useState(null);
  const [error, setError] = useState('');
  const [urgentFirst, setUrgentFirst] = useState(false);
  const [history, setHistory] = useState(null); // 출석 기록을 보는 회원

  const load = useCallback(() => {
    setList(null);
    const req = status === 'FORMER' ? api.get('/admin/former-members')
      : status === 'DORMANT' ? api.get('/admin/dormant')
      : api.get('/admin/members', { params: { status } });
    req.then((r) => setList(r.data)).catch((e) => setError(errorMessage(e)));
  }, [status]);
  useEffect(load, [load]);

  const act = async (url, body, confirmMsg) => {
    setOpen(null);
    if (confirmMsg && !window.confirm(confirmMsg)) return;
    try {
      const { data } = body === 'DELETE' ? await api.delete(url) : await api.patch(url, body);
      if (data?.message) alert(data.message);
      load();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const rename = (m) => {
    const name = window.prompt(`${m.name}님의 새 이름 (8자 이하, 중복 불가, 예: 지우A)`, m.name);
    if (name && name.trim() && name.trim() !== m.name) act(`/members/${m.id}/name`, { name: name.trim() });
  };

  const shown = (list || [])
    .filter((m) => m.name.includes(q.trim()) || (m.email || '').includes(q.trim().toLowerCase()))
    .sort((a, b) => (urgentFirst && status === 'ACTIVE'
      ? (a.daysLeft ?? 9999) - (b.daysLeft ?? 9999) : 0));

  return (
    <>
      <AdminTabs />
      <div className="segment">
        {STATUS.map((s) => <button key={s.key} className={status === s.key ? 'on' : ''} onClick={() => setStatus(s.key)}>{s.label}</button>)}
      </div>
      <input className="input" placeholder="이름 또는 이메일 검색" maxLength={LIMIT.search} value={q} onChange={(e) => setQ(e.target.value)} style={{ marginBottom: 12 }} />
      {error && <p className="error">{error}</p>}
      {!list && <div className="loading">불러오는 중…</div>}
      {status === 'ACTIVE' && (
        <div className="between" style={{ margin: '0 4px 10px', gap: 8 }}>
          <p className="tiny">출석 기한: 마지막 출석 후 30일. <span className="tag orange">2주 전</span> <span className="tag danger">1주 전</span> (방장·부방장 제외)</p>
          <label className="check tiny"><input type="checkbox" checked={urgentFirst} onChange={(e) => setUrgentFirst(e.target.checked)} />임박순</label>
        </div>
      )}
      {status === 'DORMANT' && (
        <p className="tiny" style={{ margin: '0 4px 10px' }}>
          30일 동안 출석이 없어 휴면된 회원이에요. 본인이 '해제 요청'을 하면 위에 표시돼요. 해제하면 오늘부터 다시 30일이 시작돼요.
        </p>
      )}
      {status === 'FORMER' && (
        <p className="tiny" style={{ margin: '0 4px 10px' }}>
          탈퇴·추방·가입 거절된 회원 기록이에요. 추방·가입 거절은 다시 가입할 수 없고, 탈퇴는 30일 뒤 같은 이메일로 가입할 수 있어요.
          피치 못할 사정이 확인되면 '재가입 허용'을 누르세요.
        </p>
      )}
      <section className="panel" style={{ padding: '4px 14px' }}>
        {list && shown.length === 0 && <div className="empty">해당 회원이 없어요</div>}
        {status === 'FORMER' && shown.map((f) => (
          <div key={f.id} className="list-row">
            <Avatar name={f.name} />
            <span className="grow">
              <span className="row" style={{ gap: 6 }}>
                <b>{f.name}</b>
                <span className={`tag ${FORMER_TAG[f.status]}`}>{f.statusLabel}</span>
              </span>
              <span className="tiny" style={{ display: 'block' }}>#{f.id} · {f.email}</span>
              <span className="tiny" style={{ display: 'block' }}>
                {f.gender === 'M' ? '남' : '여'} · {ageOf(f.birthYear)}세 · {f.removedAt?.slice(0, 10)} 처리
                {f.rejoinFrom && ` · ${f.rejoinFrom.slice(0, 10)}부터 재가입 가능`}
              </span>
            </span>
            <button className="btn btn-sm" onClick={() => act(`/admin/former-members/${f.id}`, 'DELETE',
              `${f.name}님 기록을 지우고 같은 이메일(${f.email})로 다시 가입할 수 있게 할까요?`)}>재가입 허용</button>
          </div>
        ))}
        {status === 'DORMANT' && shown.map((d) => (
          <div key={d.id} className="list-row">
            <Avatar name={d.name} />
            <span className="grow">
              <span className="row" style={{ gap: 6 }}>
                <b>{personLabel(d)}</b>
                {d.releaseRequestedAt && <span className="tag accent">해제 요청</span>}
              </span>
              <span className="tiny" style={{ display: 'block' }}>{d.email}</span>
              <span className="tiny" style={{ display: 'block' }}>
                마지막 출석 {d.lastAttendedOn ? formatShortDate(d.lastAttendedOn) : '-'} · {d.dormantAt?.slice(0, 10)} 휴면
                {d.releaseRequestedAt && ` · ${timeAgo(d.releaseRequestedAt)} 요청`}
              </span>
            </span>
            <button className="btn btn-sm btn-primary" onClick={() => act(`/admin/members/${d.id}/reactivate`, null,
              `${d.name}님의 휴면을 해제할까요?\n오늘부터 다시 30일 안에 출석해야 해요.`)}>휴면 해제</button>
          </div>
        ))}
        {(status === 'ACTIVE' || status === 'PENDING') && shown.map((m) => (
          <div key={m.id} className="list-row">
            <Avatar name={m.name} />
            <span className="grow">
              <span className="row" style={{ gap: 6 }}>
                <b>{personLabel(m)}</b>
                {m.role !== 'MEMBER' && <span className="tag water">{ROLE_LABEL[m.role]}</span>}
              </span>
              <span className="tiny" style={{ display: 'block' }}>{m.email}</span>
              <span className="tiny" style={{ display: 'block' }}>
                {status === 'ACTIVE'
                  ? `마지막 출석 ${m.lastAttendedOn ? formatShortDate(m.lastAttendedOn) : '-'} · 이번 달 ${m.thisMonthCount}회 · 접속 ${m.lastLoginAt ? timeAgo(m.lastLoginAt) : '-'}`
                  : `가입 신청 ${m.joinedAt?.slice(0, 10)}`}
              </span>
              {status === 'ACTIVE' && (
                <span style={{ display: 'block', marginTop: 4 }}>
                  {m.dormancyExempt
                    ? <span className="tag">출석 기한 제외</span>
                    : <span className={`tag ${deadlineTone(m.daysLeft)}`}>
                        {m.daysLeft < 0 ? '휴면 예정' : `휴면까지 D-${m.daysLeft}`} · {formatShortDate(m.dormancyDeadline)}까지
                      </span>}
                </span>
              )}
            </span>

            {status === 'PENDING' && (
              <span className="adm-row-actions">
                <button className="btn btn-sm btn-primary" onClick={() => act(`/members/${m.id}/approve`)}>승인</button>
                <button className="btn btn-sm btn-danger" onClick={() => act(`/members/${m.id}/reject`, null, `${m.name}님 가입을 거절할까요?\n회원 정보가 삭제되고, 이 이메일로는 다시 가입할 수 없어요.`)}>거절</button>
              </span>
            )}
            {status === 'ACTIVE' && m.id !== me.id && (
              <div className="adm-menu">
                <button className="icon-btn" onClick={() => setOpen(open === m.id ? null : m.id)} aria-label="관리"><Icon name="more" /></button>
                {open === m.id && (
                  <div className="adm-pop">
                    <button onClick={() => { setOpen(null); setHistory(m); }}>출석 기록</button>
                    {isOwner && m.role !== 'OWNER' && (
                      <>
                        <button onClick={() => act(`/members/${m.id}/role`, { role: m.role === 'MANAGER' ? 'MEMBER' : 'MANAGER' })}>
                          {m.role === 'MANAGER' ? '부방장 해제' : '부방장 지정'}
                        </button>
                        <button onClick={() => rename(m)}>이름 변경</button>
                        <button className="danger" onClick={() => act(`/members/${m.id}/ban`, null, `${m.name}님을 추방할까요?\n예정된 참여가 취소되고 회원 정보가 삭제돼요. 이 이메일로는 다시 가입할 수 없어요.`)}>추방</button>
                      </>
                    )}
                  </div>
                )}
              </div>
            )}
          </div>
        ))}
      </section>
      {!isOwner && status === 'ACTIVE' && <p className="tiny" style={{ margin: 10 }}>부방장 지정·이름 변경·추방은 방장만 할 수 있어요.</p>}
      {history && <AttendanceHistory member={history} onClose={() => { setHistory(null); load(); }} />}
    </>
  );
}

/** 회원 출석 기록 (최근 50건): 노쇼 처리(출석 취소)·되돌리기 */
function AttendanceHistory({ member, onClose }) {
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');
  const load = () => api.get(`/admin/members/${member.id}/attendances`).then((r) => setItems(r.data))
    .catch((e) => setError(errorMessage(e)));
  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [member.id]);

  const toggle = async (a) => {
    const action = a.canceled ? 'restore' : 'cancel';
    if (!a.canceled && !window.confirm(`${a.title} (${a.date}) 출석을 노쇼로 취소할까요?\n${member.name}님에게 알림이 가요.`)) return;
    try {
      await api.patch(`/admin/attendances/${a.id}/${action}`);
      load();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  return (
    <Sheet title={`${member.name} 출석 기록`} onClose={onClose}>
      {error && <p className="error">{error}</p>}
      {!items && !error && <div className="loading">불러오는 중…</div>}
      {items && items.length === 0 && <div className="empty">아직 출석 기록이 없어요</div>}
      {items && items.map((a) => (
        <div key={a.id} className="list-row">
          <span className="grow">
            <b style={a.canceled ? { textDecoration: 'line-through', color: 'var(--muted)' } : undefined}>{a.title}</b>
            <span className="tiny" style={{ display: 'block' }}>{formatShortDate(a.date)} · {a.type === 'MEETUP' ? '벙' : '공식일정'}{a.canceled && ' · 노쇼 처리됨'}</span>
          </span>
          <button className={`btn btn-sm ${a.canceled ? '' : 'btn-danger'}`} onClick={() => toggle(a)}>{a.canceled ? '되돌리기' : '노쇼 처리'}</button>
        </div>
      ))}
      <p className="tiny" style={{ marginTop: 10 }}>출석은 벙·공식일정 시작 2시간 뒤 자동으로 기록돼요.</p>
    </Sheet>
  );
}
