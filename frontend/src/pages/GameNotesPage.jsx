import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import Sheet from '../components/Sheet';
import { formatShortDate, todayIso } from '../utils/format';
import { LIMIT } from '../utils/limits';
import './GamePages.css';

/** 게임 메모: 벙에 출석하면 벙 제목으로 자동 추가돼요 */
export default function GameNotesPage() {
  const [notes, setNotes] = useState(null);
  const [q, setQ] = useState('');
  const [edit, setEdit] = useState(null); // {id?, title, content, playedOn}
  const [error, setError] = useState('');

  const load = () => api.get('/me/notes').then((r) => setNotes(r.data)).catch((e) => setError(errorMessage(e)));
  useEffect(() => {
    load();
  }, []);

  const shown = (notes || []).filter((n) => !q.trim()
    || n.title.includes(q.trim()) || (n.content || '').includes(q.trim()));

  return (
    <>
      <div className="between">
        <h1 className="page-title">게임 메모</h1>
        <button className="btn btn-sm btn-primary" onClick={() => setEdit({ title: '', content: '', playedOn: todayIso() })}>+ 새 메모</button>
      </div>
      <p className="tiny" style={{ margin: '0 4px 10px' }}>벙에 출석하면 벙 제목으로 메모가 자동으로 생겨요. 규칙·후기를 적어두세요.</p>
      <input className="input" style={{ marginBottom: 10 }} placeholder="메모 검색" maxLength={LIMIT.search}
        value={q} onChange={(e) => setQ(e.target.value)} />
      {error && <p className="error">{error}</p>}
      {!notes && !error && <div className="loading">불러오는 중…</div>}
      <section className="panel">
        {notes && shown.length === 0 && <div className="empty">메모가 없어요</div>}
        {shown.map((n) => (
          <button key={n.id} className="list-row note-row" onClick={() => setEdit(n)}>
            <span className="grow">
              <span className="row" style={{ gap: 6 }}>
                <b>{n.title}</b>
                {n.meetupId && <span className="tag water">벙</span>}
              </span>
              <span className="tiny note-preview">{n.content || '내용 없음'}</span>
              <span className="tiny" style={{ display: 'block' }}>{n.playedOn ? formatShortDate(n.playedOn) : ''}</span>
            </span>
          </button>
        ))}
      </section>
      {edit && <NoteSheet note={edit} onClose={(changed) => { setEdit(null); if (changed) load(); }} />}
    </>
  );
}

function NoteSheet({ note, onClose }) {
  const [form, setForm] = useState({ title: note.title, content: note.content || '', playedOn: note.playedOn || '' });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const save = async () => {
    if (!form.title.trim()) {
      setError('제목을 적어주세요');
      return;
    }
    setBusy(true);
    try {
      const body = { title: form.title.trim(), content: form.content, playedOn: form.playedOn || null };
      if (note.id) await api.put(`/me/notes/${note.id}`, body);
      else await api.post('/me/notes', body);
      onClose(true);
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  };

  const remove = async () => {
    if (!window.confirm('이 메모를 지울까요?')) return;
    try {
      await api.delete(`/me/notes/${note.id}`);
      onClose(true);
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  return (
    <Sheet title={note.id ? '메모 수정' : '새 메모'} onClose={() => onClose(false)} footer={(
      <div className="row" style={{ gap: 8 }}>
        {note.id && <button className="btn btn-danger" onClick={remove}>삭제</button>}
        <button className="btn btn-primary grow" disabled={busy} onClick={save}>저장</button>
      </div>
    )}>
      <div className="field">
        <label>게임 / 제목</label>
        <input className="input" value={form.title} maxLength={LIMIT.noteTitle} onChange={set('title')} />
      </div>
      <div className="field">
        <label>플레이한 날</label>
        <input className="input" type="date" value={form.playedOn} onChange={set('playedOn')} />
      </div>
      <div className="field">
        <label>메모 <small className="tiny">{form.content.length}/{LIMIT.noteContent}</small></label>
        <textarea className="textarea" rows={7} value={form.content} maxLength={LIMIT.noteContent}
          placeholder="규칙, 전략, 같이 한 사람, 후기…" onChange={set('content')} />
      </div>
      {note.meetupId && <p className="tiny"><Link to={`/meetups/${note.meetupId}`}>이 벙 보기 →</Link></p>}
      {error && <p className="error">{error}</p>}
    </Sheet>
  );
}
