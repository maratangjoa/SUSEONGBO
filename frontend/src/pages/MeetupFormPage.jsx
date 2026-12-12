import { useEffect, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import RoomInput, { roomValue } from '../components/RoomInput';
import { CATEGORY_COLOR, CATEGORY_OPTIONS, todayIso } from '../utils/format';
import { defaultTimes, isPast, pastMessage, seoulNow, useMinuteTick } from '../utils/time';
import { LIMIT } from '../utils/limits';
import './MeetupFormPage.css';

export default function MeetupFormPage() {
  const { id } = useParams();
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const editing = Boolean(id);
  const initialDate = params.get('date') || todayIso();
  const initialTimes = defaultTimes(); // 기본 18:00~22:00 (지난 시간이면 빨간 글씨로 안내)
  const [f, setF] = useState({
    category: 'STRATEGY', title: '', gmName: '', date: initialDate,
    startTime: initialTimes.start, endTime: initialTimes.end, room: '', capacity: 4, description: '',
  });
  const [original, setOriginal] = useState(null); // 수정할 때 원래 날짜·시작 시간
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });
  useMinuteTick();
  // 지난 시간이면 바로 빨간 글씨 + 만들기 버튼 잠금 (수정할 때는 날짜·시작 시간을 바꾼 경우만)
  const timeChanged = !original || original.date !== f.date || original.startTime !== f.startTime;
  const past = timeChanged && isPast(f.date, f.startTime);

  useEffect(() => {
    if (!editing) return;
    api.get(`/meetups/${id}`).then(({ data: m }) => {
      setF({
        category: m.category, title: m.title, gmName: m.gmName || '', date: m.date,
        startTime: m.startTime.slice(0, 5), endTime: m.endTime.slice(0, 5), room: m.room && /^\d+$/.test(m.room) ? m.room : '',
        capacity: m.capacity, description: m.description || '',
      });
      setOriginal({ date: m.date, startTime: m.startTime.slice(0, 5) });
    }).catch((e) => setError(errorMessage(e)));
  }, [editing, id]);

  const submit = async (e) => {
    e.preventDefault();
    const room = roomValue(f.room);
    if (room === null) {
      setError('방 번호는 20~33번 중 하나로 입력해 주세요.');
      return;
    }
    // 지난 시간 확인 (수정할 때는 날짜·시작 시간을 바꾼 경우만, 서버와 같은 규칙)
    if (past) {
      setError(pastMessage('시작 시간'));
      return;
    }
    setBusy(true);
    setError('');
    try {
      const body = { ...f, room, capacity: Number(f.capacity) };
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
          <input className="input" value={f.title} onChange={set('title')} maxLength={LIMIT.title} placeholder="예: 아그리콜라" />
        </div>
        {['MURDER', 'MAFIA', 'COMPETITION'].includes(f.category) && (
          <div className="field">
            <label>{f.category === 'COMPETITION' ? '진행자' : 'GM'} (선택)</label>
            <input className="input" value={f.gmName} onChange={set('gmName')} maxLength={LIMIT.gm} />
          </div>
        )}
        <div className="field">
          <label>날짜</label>
          <input type="date" className={`input${past && f.date < seoulNow().date ? ' input-error' : ''}`} value={f.date} min={editing ? undefined : seoulNow().date} onChange={set('date')} />
        </div>
        <div className="field">
          <span className="label">시간</span>
          <div className="two">
            <input type="time" className={`input${past ? ' input-error' : ''}`} value={f.startTime} onChange={set('startTime')} aria-invalid={past} />
            <input type="time" className="input" value={f.endTime} onChange={set('endTime')} />
          </div>
          {past && <p className="error time-past">{pastMessage('시작 시간')}</p>}
        </div>
        <RoomInput value={f.room} onChange={(v) => setF({ ...f, room: v })} />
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
          <textarea className="textarea" maxLength={LIMIT.description} value={f.description} onChange={set('description')} placeholder="난이도, 룰 숙지, 준비물 등" />
        </div>
      </div>
      <p className="hint" style={{ margin: '10px 4px' }}>
        {editing ? '수정하면 참여 확정된 사람에게 알림이 가요.' : '등록하면 전체 회원에게 알림이 가요.'}
      </p>
      {error && <p className="error">{error}</p>}
      <button className="btn btn-primary btn-block" disabled={busy || !f.title.trim() || past}>{editing ? '수정 완료' : '벙 열기'}</button>
    </form>
  );
}
