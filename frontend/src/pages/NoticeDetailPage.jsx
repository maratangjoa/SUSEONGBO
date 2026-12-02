import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { NOTICE_TABS } from './NoticeListPage';
import './Notice.css';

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

  if (!n) return <div className="page">{error ? <p className="error-text">{error}</p> : <div className="loading">불러오는 중…</div>}</div>;

  return (
    <div className="page">
      <button className="back-link" onClick={() => navigate(-1)}>‹ 뒤로</button>
      <article className="card">
        <span className="badge badge-gray">{NOTICE_TABS.find((t) => t.key === n.category)?.label}</span>
        <h1 style={{ fontSize: 21, margin: '10px 0 6px' }}>{n.title}</h1>
        <p className="muted" style={{ margin: 0 }}>{n.authorName} · {n.createdAt.slice(0, 10)}</p>
        <div className="divider" />
        <p className="notice-body">{n.content}</p>
      </article>
      {error && <p className="error-text">{error}</p>}
      {isManager && (
        <div className="btn-row">
          <Link to={`/notices/${n.id}/edit`} className="btn">수정</Link>
          <button className="btn btn-danger" onClick={remove}>삭제</button>
        </div>
      )}
    </div>
  );
}
