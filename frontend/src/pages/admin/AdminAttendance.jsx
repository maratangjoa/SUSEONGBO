import { useCallback, useEffect, useState } from 'react';
import api, { errorMessage } from '../../api/client';
import { formatShortDate, timeAgo } from '../../utils/format';
import AdminTabs from './AdminTabs';

const TABS = [
  { key: 'PENDING', label: '처리 대기' },
  { key: 'DONE', label: '처리 완료' },
];

/** 노쇼 신고: 확정하면 해당 출석이 취소되고 회원에게 알림이 가요 */
export default function AdminAttendance() {
  const [tab, setTab] = useState('PENDING');
  const [list, setList] = useState(null);
  const [error, setError] = useState('');

  const load = useCallback(() => {
    setList(null);
    api.get('/admin/noshow-reports').then((r) => setList(r.data)).catch((e) => setError(errorMessage(e)));
  }, []);
  useEffect(load, [load]);

  const act = async (r, action) => {
    const msg = action === 'accept'
      ? `${r.memberName}님의 "${r.title}" 출석을 취소할까요?\n본인에게 알림이 가요.`
      : '이 신고를 기각할까요?';
    if (!window.confirm(msg)) return;
    try {
      await api.patch(`/admin/noshow-reports/${r.id}/${action}`);
      load();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const shown = (list || []).filter((r) => (tab === 'PENDING' ? r.status === 'PENDING' : r.status !== 'PENDING'));

  return (
    <>
      <AdminTabs />
      <div className="chips" style={{ marginBottom: 10 }}>
        {TABS.map((t) => (
          <button key={t.key} className={`chip ${tab === t.key ? 'on' : ''}`} onClick={() => setTab(t.key)}>{t.label}</button>
        ))}
      </div>
      <p className="tiny" style={{ margin: '0 4px 10px' }}>
        같은 일정에 출석한 회원이 신고할 수 있어요. 확정하면 출석이 취소되고 마지막 출석일이 다시 계산돼요.
      </p>
      {error && <p className="error">{error}</p>}
      {!list && !error && <div className="loading">불러오는 중…</div>}
      <section className="panel">
        {list && shown.length === 0 && <div className="empty">신고가 없어요</div>}
        {shown.map((r) => (
          <div key={r.id} className="list-row">
            <span className="grow">
              <span className="row" style={{ gap: 6 }}>
                <b>{r.memberName}</b>
                {r.status === 'ACCEPTED' && <span className="tag danger">노쇼 확정</span>}
                {r.status === 'DISMISSED' && <span className="tag">기각</span>}
              </span>
              <span className="tiny" style={{ display: 'block' }}>
                {formatShortDate(r.date)} · {r.type === 'MEETUP' ? '벙' : '공식일정'} · {r.title}
              </span>
              <span className="tiny" style={{ display: 'block' }}>
                신고 {r.reporterName} · {timeAgo(r.createdAt)}{r.reason && ` · "${r.reason}"`}
              </span>
            </span>
            {r.status === 'PENDING' && (
              <span className="row" style={{ gap: 6 }}>
                <button className="btn btn-sm" onClick={() => act(r, 'dismiss')}>기각</button>
                <button className="btn btn-sm btn-danger" onClick={() => act(r, 'accept')}>확정</button>
              </span>
            )}
          </div>
        ))}
      </section>
      <p className="tiny" style={{ margin: 10 }}>잘못 확정했다면 회원 탭 → 해당 회원 ⋯ → 출석 기록에서 되돌릴 수 있어요.</p>
    </>
  );
}
