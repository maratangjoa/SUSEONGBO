import { useEffect, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { NOTICE_TABS } from './NoticeListPage';

export default function NoticeFormPage() {
  const { id } = useParams();
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const [form, setForm] = useState({ category: params.get('c') || 'NOTICE', title: '', content: '', pinned: false });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!id) return;
    api
      .get(`/notices/${id}`)
      .then(({ data }) => setForm({ category: data.category, title: data.title, content: data.content, pinned: data.pinned }))
      .catch((e) => setError(errorMessage(e)));
  }, [id]);

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      const { data } = id ? await api.put(`/notices/${id}`, form) : await api.post('/notices', form);
      navigate(`/notices/${data.id}`, { replace: true });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="page">
      <button className="back-link" onClick={() => navigate(-1)}>‹ 뒤로</button>
      <h1 className="page-title">{id ? '글 수정' : '글쓰기'}</h1>
      <form className="card" onSubmit={submit}>
        <div className="field">
          <span className="label">분류</span>
          <div className="chips">
            {NOTICE_TABS.map((t) => (
              <button type="button" key={t.key} className={`chip ${form.category === t.key ? 'active' : ''}`}
                onClick={() => setForm({ ...form, category: t.key })}>{t.label}</button>
            ))}
          </div>
        </div>
        <div className="field">
          <label>제목</label>
          <input className="input" value={form.title} maxLength={100} onChange={(e) => setForm({ ...form, title: e.target.value })} />
        </div>
        <div className="field">
          <label>내용</label>
          <textarea className="textarea" style={{ minHeight: 240 }} value={form.content}
            onChange={(e) => setForm({ ...form, content: e.target.value })} />
        </div>
        <label className="check" style={{ marginBottom: 16 }}>
          <input type="checkbox" checked={form.pinned} onChange={(e) => setForm({ ...form, pinned: e.target.checked })} />
          상단 고정
        </label>
        {error && <p className="error-text">{error}</p>}
        <button className="btn btn-primary btn-block" disabled={busy || !form.title.trim() || !form.content.trim()}>저장</button>
      </form>
    </div>
  );
}
