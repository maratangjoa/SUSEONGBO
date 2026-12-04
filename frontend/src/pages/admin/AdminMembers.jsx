import { useCallback, useEffect, useState } from 'react';
import api, { errorMessage } from '../../api/client';
import { useAuth } from '../../auth/AuthContext';
import Avatar from '../../components/Avatar';
import Icon from '../../components/Icon';
import { ROLE_LABEL, formatShortDate, personLabel, timeAgo } from '../../utils/format';
import { LIMIT } from '../../utils/limits';
import AdminTabs from './AdminTabs';

const STATUS = [
  { key: 'ACTIVE', label: '활동' },
  { key: 'PENDING', label: '가입 대기' },
  { key: 'FORMER', label: '이전 회원' },
];
const FORMER_TAG = { WITHDRAWN: 'water', BANNED: 'danger', REJECTED: 'lotus' };
const ageOf = (y) => new Date().getFullYear() - y + 1;

export default function AdminMembers() {
  const { member: me, isOwner } = useAuth();
  const [status, setStatus] = useState('ACTIVE');
  const [list, setList] = useState(null);
  const [q, setQ] = useState('');
  const [open, setOpen] = useState(null);
  const [error, setError] = useState('');

  const load = useCallback(() => {
    setList(null);
    const req = status === 'FORMER' ? api.get('/admin/former-members') : api.get('/admin/members', { params: { status } });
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
    const name = window.prompt(`${m.name}님의 새 이름 (중복 불가, 예: 지우A)`, m.name);
    if (name && name.trim() && name.trim() !== m.name) act(`/members/${m.id}/name`, { name: name.trim() });
  };

  const shown = (list || []).filter((m) => m.name.includes(q.trim()) || (m.email || '').includes(q.trim().toLowerCase()));

  return (
    <>
      <AdminTabs />
      <div className="segment">
        {STATUS.map((s) => <button key={s.key} className={status === s.key ? 'on' : ''} onClick={() => setStatus(s.key)}>{s.label}</button>)}
      </div>
      <input className="input" placeholder="이름 또는 이메일 검색" maxLength={LIMIT.search} value={q} onChange={(e) => setQ(e.target.value)} style={{ marginBottom: 12 }} />
      {error && <p className="error">{error}</p>}
      {!list && <div className="loading">불러오는 중…</div>}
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
        {status !== 'FORMER' && shown.map((m) => (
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
                  ? `마지막 참여 ${m.lastParticipationDate ? formatShortDate(m.lastParticipationDate) : '-'} · 이번 달 ${m.thisMonthCount}회 · 접속 ${m.lastLoginAt ? timeAgo(m.lastLoginAt) : '-'}`
                  : `가입 신청 ${m.joinedAt?.slice(0, 10)}`}
              </span>
            </span>

            {status === 'PENDING' && (
              <span className="adm-row-actions">
                <button className="btn btn-sm btn-primary" onClick={() => act(`/members/${m.id}/approve`)}>승인</button>
                <button className="btn btn-sm btn-danger" onClick={() => act(`/members/${m.id}/reject`, null, `${m.name}님 가입을 거절할까요?\n회원 정보가 삭제되고, 이 이메일로는 다시 가입할 수 없어요.`)}>거절</button>
              </span>
            )}
            {status === 'ACTIVE' && isOwner && m.id !== me.id && m.role !== 'OWNER' && (
              <div className="adm-menu">
                <button className="icon-btn" onClick={() => setOpen(open === m.id ? null : m.id)} aria-label="관리"><Icon name="more" /></button>
                {open === m.id && (
                  <div className="adm-pop">
                    <button onClick={() => act(`/members/${m.id}/role`, { role: m.role === 'MANAGER' ? 'MEMBER' : 'MANAGER' })}>
                      {m.role === 'MANAGER' ? '부방장 해제' : '부방장 지정'}
                    </button>
                    <button onClick={() => rename(m)}>이름 변경</button>
                    <button className="danger" onClick={() => act(`/members/${m.id}/ban`, null, `${m.name}님을 추방할까요?\n예정된 참여가 취소되고 회원 정보가 삭제돼요. 이 이메일로는 다시 가입할 수 없어요.`)}>추방</button>
                  </div>
                )}
              </div>
            )}
          </div>
        ))}
      </section>
      {!isOwner && status === 'ACTIVE' && <p className="tiny" style={{ margin: 10 }}>부방장 지정·이름 변경·추방은 방장만 할 수 있어요.</p>}
    </>
  );
}
