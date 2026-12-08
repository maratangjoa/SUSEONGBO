import { useEffect, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { NOTICE_TABS } from './NoticeListPage';
import { LIMIT } from '../utils/limits';

export default function NoticeFormPage() {
  const { id } = useParams();
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const [f, setF] = useState({ category: params.get('c') || 'NOTICE', title: '', content: '', pinned: false });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!id) return;
    api.get(`/notices/${id}`).then(({ data }) => setF({ category: data.category, title: data.title, content: data.content, pinned: data.pinned }))
      .catch((e) => setError(errorMessage(e)));
  }, [id]);

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      const { data } = id ? await api.put(`/notices/${id}`, f) : await api.post('/notices', f);
      navigate(`/notices/${data.id}`, { replace: true });
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit}>
      <h1 className="page-title">{id ? '글 수정' : '글쓰기'}</h1>
      <div className="segment">
        {NOTICE_TABS.map((t) => (
          <button type="button" key={t.key} className={f.category === t.key ? 'on' : ''} onClick={() => setF({ ...f, category: t.key })}>{t.label}</button>
        ))}
      </div>
      <div className="panel">
        <div className="field"><label>제목</label><input className="input" maxLength={LIMIT.noticeTitle} value={f.title} onChange={(e) => setF({ ...f, title: e.target.value })} /></div>
        <div className="field"><label>내용</label><textarea className="textarea" style={{ minHeight: 240 }} maxLength={LIMIT.noticeContent} value={f.content} onChange={(e) => setF({ ...f, content: e.target.value })} /></div>
        <div className="between"><b>상단 고정</b>
          <label className="switch"><input type="checkbox" checked={f.pinned} onChange={(e) => setF({ ...f, pinned: e.target.checked })} /><span /></label>
        </div>
      </div>
      {error && <p className="error">{error}</p>}
      <button className="btn btn-primary btn-block" style={{ marginTop: 16 }} disabled={busy || !f.title.trim() || !f.content.trim()}>저장</button>
    </form>
  );
}
