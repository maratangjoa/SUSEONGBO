import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import Icon from '../components/Icon';

export const NOTICE_TABS = [
  { key: 'NOTICE', label: '공지' },
  { key: 'RULE', label: '모임 규칙' },
  { key: 'GUIDE', label: '사용 가이드' },
];

export default function NoticeListPage() {
  const [params, setParams] = useSearchParams();
  const category = NOTICE_TABS.some((t) => t.key === params.get('c')) ? params.get('c') : 'NOTICE';
  const { isManager } = useAuth();
  const [list, setList] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    setList(null);
    api.get('/notices', { params: { category } }).then((r) => setList(r.data)).catch((e) => setError(errorMessage(e)));
  }, [category]);

  return (
    <>
      <div className="between">
        <h1 className="page-title">공지</h1>
        {isManager && <Link to={`/notices/new?c=${category}`} className="btn btn-sm btn-primary"><Icon name="plus" size={16} /> 글쓰기</Link>}
      </div>
      <div className="segment">
        {NOTICE_TABS.map((t) => (
          <button key={t.key} className={category === t.key ? 'on' : ''} onClick={() => setParams({ c: t.key })}>{t.label}</button>
        ))}
      </div>
      {error && <p className="error">{error}</p>}
      {!list && !error && <div className="loading">불러오는 중…</div>}
      <section className="panel" style={{ padding: '4px 16px' }}>
        {list?.length === 0 && <div className="empty">아직 글이 없어요</div>}
        {list?.map((n) => (
          <Link key={n.id} to={`/notices/${n.id}`} className="list-row">
            <span className="grow">
              <span className="row" style={{ gap: 6 }}>{n.pinned && <span className="tag accent">📌 고정</span>}<b className="title">{n.title}</b></span>
              <span className="tiny">{n.authorName} · {n.createdAt.slice(0, 10)}</span>
            </span>
            <Icon name="right" size={18} />
          </Link>
        ))}
      </section>
    </>
  );
}
