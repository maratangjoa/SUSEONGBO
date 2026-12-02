import { useState } from 'react';
import api, { errorMessage } from '../../api/client';
import Frog from '../../components/Frog';
import AdminTabs from './AdminTabs';

/** 전체 회원에게 알림 보내기 (알림함 + 휴대폰 푸시) */
export default function AdminBroadcast() {
  const [f, setF] = useState({ title: '', body: '', link: '' });
  const [msg, setMsg] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const send = async () => {
    if (!window.confirm('활동 중인 전체 회원에게 알림을 보낼까요?')) return;
    setBusy(true);
    setError('');
    setMsg('');
    try {
      const { data } = await api.post('/admin/broadcast', f);
      setMsg(data.message);
      setF({ title: '', body: '', link: '' });
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <AdminTabs />
      <section className="panel">
        <div className="field"><label>제목</label><input className="input" maxLength={100} value={f.title} placeholder="예: 이번 주 정모 장소 변경!" onChange={(e) => setF({ ...f, title: e.target.value })} /></div>
        <div className="field"><label>내용</label><textarea className="textarea" maxLength={300} value={f.body} onChange={(e) => setF({ ...f, body: e.target.value })} /></div>
        <div className="field">
          <label>누르면 이동할 화면 (선택)</label>
          <select className="select" value={f.link} onChange={(e) => setF({ ...f, link: e.target.value })}>
            <option value="">알림함</option>
            <option value="/notices">공지</option>
            <option value="/calendar">캘린더</option>
            <option value="/meetups">벙 목록</option>
          </select>
        </div>
        <p className="tiny" style={{ marginBottom: 8 }}>미리보기</p>
        <div className="preview">
          <Frog size={36} dice={false} />
          <div><b>📣 {f.title || '제목'}</b><br /><small>{f.body || '내용'}</small></div>
        </div>
        {msg && <p className="success">{msg}</p>}
        {error && <p className="error">{error}</p>}
        <button className="btn btn-frog btn-block" style={{ marginTop: 14 }} onClick={send} disabled={busy || !f.title.trim()}>전체에게 보내기</button>
      </section>
    </>
  );
}
