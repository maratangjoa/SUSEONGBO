import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { NOTICE_TABS } from './NoticeListPage';

export default function NoticeDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { isManager } = useAuth();
  const [n, setN] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get(`/notices/${id}`).then((r) => setN(r.data)).catch((e) => setError(errorMessage(e)));
  }, [id]);

  const remove = async () => {
    if (!window.confirm('이 글을 삭제할까요?')) return;
    try {
      await api.delete(`/notices/${id}`);
      navigate(`/notices?c=${n.category}`, { replace: true });
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  if (!n) return error ? <p className="error">{error}</p> : <div className="loading">불러오는 중…</div>;
  return (
    <>
      <article className="panel">
        <span className="tag primary">{NOTICE_TABS.find((t) => t.key === n.category)?.label}</span>
        <h1 style={{ fontSize: 22, fontWeight: 900, margin: '10px 0 4px' }}>{n.title}</h1>
        <p className="tiny">{n.authorName} · {n.createdAt.slice(0, 10)}</p>
        <hr style={{ border: 'none', borderTop: '1px solid var(--line)', margin: '14px 0' }} />
        <p style={{ whiteSpace: 'pre-wrap', lineHeight: 1.75 }}>{n.content}</p>
      </article>
      {error && <p className="error">{error}</p>}
      {isManager && (
        <div className="row" style={{ marginTop: 14 }}>
          <Link to={`/notices/${n.id}/edit`} className="btn" style={{ flex: 1 }}>수정</Link>
          <button className="btn btn-danger" style={{ flex: 1 }} onClick={remove}>삭제</button>
        </div>
      )}
    </>
  );
}
