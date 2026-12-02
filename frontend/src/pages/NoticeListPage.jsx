import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import './Notice.css';

export const NOTICE_TABS = [
  { key: 'NOTICE', label: '공지사항' },
  { key: 'RULE', label: '모임 규칙' },
  { key: 'GUIDE', label: '사용 가이드' },
];

export default function NoticeListPage() {
  const [params, setParams] = useSearchParams();
  const category = NOTICE_TABS.some((t) => t.key === params.get('c')) ? params.get('c') : 'NOTICE';
  const [list, setList] = useState(null);
  const [error, setError] = useState('');
  const { isManager } = useAuth();

  useEffect(() => {
    setList(null);
    api.get('/notices', { params: { category } }).then((r) => setList(r.data)).catch((e) => setError(errorMessage(e)));
  }, [category]);

  return (
    <div className="page">
      <h1 className="page-title">📢 공지</h1>
      <div className="tabs-pill">
        {NOTICE_TABS.map((t) => (
          <button key={t.key} className={category === t.key ? 'active' : ''} onClick={() => setParams({ c: t.key })}>
            {t.label}
          </button>
        ))}
      </div>
      {isManager && (
        <Link to={`/notices/new?c=${category}`} className="btn btn-primary btn-block" style={{ marginBottom: 14 }}>
          + 글쓰기
        </Link>
      )}
      {error && <p className="error-text">{error}</p>}
      {!list && !error && <div className="loading">불러오는 중…</div>}
      {list && list.length === 0 && <div className="empty">아직 등록된 글이 없어요.</div>}
      {list?.map((n) => (
        <Link key={n.id} to={`/notices/${n.id}`} className="notice-item">
          <div className="notice-item-title">
            {n.pinned && <span className="badge badge-orange">고정</span>}
            <b>{n.title}</b>
          </div>
          <span className="muted">{n.authorName} · {n.createdAt.slice(0, 10)}</span>
        </Link>
      ))}
    </div>
  );
}
