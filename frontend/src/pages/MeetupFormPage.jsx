import { useEffect, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import { CATEGORY_COLOR, CATEGORY_OPTIONS, roomText, todayIso } from '../utils/format';
import './MeetupFormPage.css';

export default function MeetupFormPage() {
  const { id } = useParams();
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const editing = Boolean(id);
  const [f, setF] = useState({
    category: 'STRATEGY', title: '', gmName: '', date: params.get('date') || todayIso(),
    startTime: '14:00', endTime: '18:00', room: '', capacity: 4, description: '',
  });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });

  useEffect(() => {
    if (!editing) return;
    api.get(`/meetups/${id}`).then(({ data: m }) => setF({
      category: m.category, title: m.title, gmName: m.gmName || '', date: m.date,
      startTime: m.startTime.slice(0, 5), endTime: m.endTime.slice(0, 5), room: m.room || '',
      capacity: m.capacity, description: m.description || '',
    })).catch((e) => setError(errorMessage(e)));
  }, [editing, id]);

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      const body = { ...f, capacity: Number(f.capacity) };
      const { data } = editing ? await api.put(`/meetups/${id}`, body) : await api.post('/meetups', body);
      navigate(`/meetups/${data.id}`, { replace: true });
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit}>
      <h1 className="page-title">{editing ? '벙 수정' : '벙 열기'}</h1>

      <p className="step">1. 어떤 벙인가요?</p>
      <div className="cat-grid">
        {CATEGORY_OPTIONS.map((c) => (
          <button type="button" key={c.value} className={`cat-tile ${f.category === c.value ? 'on' : ''}`}
            style={{ '--cc': CATEGORY_COLOR[c.value] }} onClick={() => setF({ ...f, category: c.value })}>
            {c.label}
          </button>
        ))}
      </div>

      <p className="step">2. 자세한 내용</p>
      <div className="panel">
        <div className="field">
          <label>게임 / 테마</label>
          <input className="input" value={f.title} onChange={set('title')} maxLength={100} placeholder="예: 아그리콜라" />
        </div>
        {['MURDER', 'MAFIA', 'COMPETITION'].includes(f.category) && (
          <div className="field">
            <label>{f.category === 'COMPETITION' ? '진행자' : 'GM'} (선택)</label>
            <input className="input" value={f.gmName} onChange={set('gmName')} maxLength={20} />
          </div>
        )}
        <div className="field">
          <label>날짜</label>
          <input type="date" className="input" value={f.date} onChange={set('date')} />
        </div>
        <div className="field">
          <span className="label">시간</span>
          <div className="two">
            <input type="time" className="input" value={f.startTime} onChange={set('startTime')} />
            <input type="time" className="input" value={f.endTime} onChange={set('endTime')} />
          </div>
        </div>
        <div className="field">
          <label>방 번호 (나중에 정해도 돼요)</label>
          <input className="input" value={f.room} onChange={set('room')} maxLength={30} placeholder="예: 3 · 비워두면 방 미정" />
          <p className="hint">{roomText(f.room)} · 방이 정해지면 벙 화면에서 바로 바꿀 수 있어요</p>
        </div>
        <div className="field">
          <label>모집 인원 (나 포함)</label>
          <div className="stepper">
            <button type="button" onClick={() => setF({ ...f, capacity: Math.max(2, Number(f.capacity) - 1) })}>−</button>
            <b>{f.capacity}명</b>
            <button type="button" onClick={() => setF({ ...f, capacity: Math.min(30, Number(f.capacity) + 1) })}>+</button>
          </div>
        </div>
        <div className="field" style={{ marginBottom: 0 }}>
          <label>설명 (선택)</label>
          <textarea className="textarea" value={f.description} onChange={set('description')} placeholder="난이도, 룰 숙지, 준비물 등" />
        </div>
      </div>
      <p className="hint" style={{ margin: '10px 4px' }}>
        {editing ? '수정하면 참여 확정된 사람에게 알림이 가요.' : '등록하면 전체 회원에게 알림이 가요.'}
      </p>
      {error && <p className="error">{error}</p>}
      <button className="btn btn-primary btn-block" disabled={busy || !f.title.trim()}>{editing ? '수정 완료' : '벙 열기'}</button>
    </form>
  );
}
