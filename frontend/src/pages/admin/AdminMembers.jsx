import { useCallback, useEffect, useState } from 'react';
import api, { errorMessage } from '../../api/client';
import { useAuth } from '../../auth/AuthContext';
import Avatar from '../../components/Avatar';
import Icon from '../../components/Icon';
import { ROLE_LABEL, formatShortDate, personLabel, timeAgo } from '../../utils/format';
import AdminTabs from './AdminTabs';

const STATUS = [
  { key: 'ACTIVE', label: '활동' },
  { key: 'PENDING', label: '가입 대기' },
  { key: 'BANNED', label: '강퇴' },
  { key: 'WITHDRAWN', label: '탈퇴' },
];

export default function AdminMembers() {
  const { member: me, isOwner } = useAuth();
  const [status, setStatus] = useState('ACTIVE');
  const [list, setList] = useState(null);
  const [q, setQ] = useState('');
  const [open, setOpen] = useState(null);
  const [error, setError] = useState('');

  const load = useCallback(() => {
    setList(null);
    api.get('/admin/members', { params: { status } }).then((r) => setList(r.data)).catch((e) => setError(errorMessage(e)));
  }, [status]);
  useEffect(load, [load]);

  const act = async (url, body, confirmMsg) => {
    setOpen(null);
    if (confirmMsg && !window.confirm(confirmMsg)) return;
    try {
      const { data } = await api.patch(url, body);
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

  const shown = (list || []).filter((m) => m.name.includes(q.trim()) || m.loginId.includes(q.trim()));

  return (
    <>
      <AdminTabs />
      <div className="segment">
        {STATUS.map((s) => <button key={s.key} className={status === s.key ? 'on' : ''} onClick={() => setStatus(s.key)}>{s.label}</button>)}
      </div>
      <input className="input" placeholder="이름 또는 아이디 검색" value={q} onChange={(e) => setQ(e.target.value)} style={{ marginBottom: 12 }} />
      {error && <p className="error">{error}</p>}
      {!list && <div className="loading">불러오는 중…</div>}
      <section className="panel" style={{ padding: '4px 14px' }}>
        {list && shown.length === 0 && <div className="empty">해당 회원이 없어요</div>}
        {shown.map((m) => (
          <div key={m.id} className="list-row">
            <Avatar name={m.name} />
            <span className="grow">
              <span className="row" style={{ gap: 6 }}>
                <b>{personLabel(m)}</b>
                {m.role !== 'MEMBER' && <span className="tag water">{ROLE_LABEL[m.role]}</span>}
              </span>
              <span className="tiny" style={{ display: 'block' }}>@{m.loginId} · {m.email}</span>
              <span className="tiny" style={{ display: 'block' }}>
                {status === 'ACTIVE'
                  ? `마지막 참여 ${m.lastParticipationDate ? formatShortDate(m.lastParticipationDate) : '-'} · 이번 달 ${m.thisMonthCount}회 · 접속 ${m.lastLoginAt ? timeAgo(m.lastLoginAt) : '-'}`
                  : `가입 ${m.joinedAt?.slice(0, 10)}`}
              </span>
            </span>

            {status === 'PENDING' && (
              <span className="adm-row-actions">
                <button className="btn btn-sm btn-primary" onClick={() => act(`/members/${m.id}/approve`)}>승인</button>
                <button className="btn btn-sm btn-danger" onClick={() => act(`/members/${m.id}/reject`, null, `${m.name}님 가입을 거절할까요?`)}>거절</button>
              </span>
            )}
            {status === 'BANNED' && isOwner && (
              <button className="btn btn-sm" onClick={() => act(`/admin/members/${m.id}/unban`, null, `${m.name}님의 강퇴를 해제할까요?`)}>해제</button>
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
                    <button className="danger" onClick={() => act(`/members/${m.id}/ban`, null, `${m.name}님을 강퇴할까요?\n예정된 참여가 모두 취소되고 로그인이 막혀요.`)}>강퇴</button>
                  </div>
                )}
              </div>
            )}
          </div>
        ))}
      </section>
      {!isOwner && status === 'ACTIVE' && <p className="tiny" style={{ margin: 10 }}>부방장 지정·이름 변경·강퇴는 방장만 할 수 있어요.</p>}
    </>
  );
}
