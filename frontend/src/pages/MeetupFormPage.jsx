import { useEffect, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { CATEGORY_OPTIONS, todayIso } from '../utils/format';

export default function MeetupFormPage() {
  const { id } = useParams();
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const editing = Boolean(id);
  const [form, setForm] = useState({
    category: 'STRATEGY',
    title: '',
    gmName: '',
    date: params.get('date') || todayIso(),
    startTime: '14:00',
    endTime: '18:00',
    location: '',
    capacity: 4,
    description: '',
  });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!editing) return;
    api
      .get(`/meetups/${id}`)
      .then(({ data: m }) =>
        setForm({
          category: m.category,
          title: m.title,
          gmName: m.gmName || '',
          date: m.date,
          startTime: m.startTime.slice(0, 5),
          endTime: m.endTime.slice(0, 5),
          location: m.location || '',
          capacity: m.capacity,
          description: m.description || '',
        })
      )
      .catch((e) => setError(errorMessage(e)));
  }, [editing, id]);

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const body = { ...form, capacity: Number(form.capacity) };
      const { data } = editing ? await api.put(`/meetups/${id}`, body) : await api.post('/meetups', body);
      navigate(`/meetups/${data.id}`, { replace: true });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="page">
      <button className="back-link" onClick={() => navigate(-1)}>‹ 뒤로</button>
      <h1 className="page-title">{editing ? '개별 일정 수정' : '개별 일정 만들기'}</h1>
      <form className="card" onSubmit={submit}>
        <div className="field">
          <span className="label">1) 어떤 벙인가요?</span>
          <div className="chips">
            {CATEGORY_OPTIONS.map((c) => (
              <button type="button" key={c.value} className={`chip ${form.category === c.value ? 'active' : ''}`}
                onClick={() => setForm({ ...form, category: c.value })}>{c.label}</button>
            ))}
          </div>
        </div>
        <span className="label" style={{ display: 'block', margin: '18px 0 10px', fontSize: 13, fontWeight: 700, color: 'var(--sub)' }}>
          2) 세부 내용
        </span>
        <div className="field">
          <label>게임 / 테마명</label>
          <input className="input" value={form.title} onChange={set('title')} maxLength={100} placeholder="예: 알렉산드리아 대도서관" />
        </div>
        {['MURDER', 'MAFIA', 'COMPETITION'].includes(form.category) && (
          <div className="field">
            <label>{form.category === 'COMPETITION' ? '진행자 (선택)' : 'GM (선택)'}</label>
            <input className="input" value={form.gmName} onChange={set('gmName')} maxLength={20} placeholder="예: 소리" />
          </div>
        )}
        <div className="field">
          <label>날짜</label>
          <input type="date" className="input" value={form.date} onChange={set('date')} />
        </div>
        <div className="field">
          <span className="label">시간</span>
          <div className="inline">
            <input type="time" className="input" value={form.startTime} onChange={set('startTime')} />
            <span style={{ flex: '0 0 auto' }}>~</span>
            <input type="time" className="input" value={form.endTime} onChange={set('endTime')} />
          </div>
        </div>
        <div className="field">
          <label>장소</label>
          <input className="input" value={form.location} onChange={set('location')} maxLength={100} placeholder="예: 더홀릭" />
        </div>
        <div className="field">
          <label>모집 인원 (나 포함)</label>
          <input type="number" className="input" min={2} max={30} value={form.capacity} onChange={set('capacity')} />
        </div>
        <div className="field">
          <label>설명 (선택)</label>
          <textarea className="textarea" value={form.description} onChange={set('description')}
            placeholder="난이도, 룰 숙지 여부, 준비물 등" />
        </div>
        {error && <p className="error-text">{error}</p>}
        <button className="btn btn-primary btn-block" disabled={busy || !form.title.trim()}>
          {editing ? '수정 완료' : '일정 만들기'}
        </button>
      </form>
    </div>
  );
}
