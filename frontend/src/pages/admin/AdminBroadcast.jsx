import { useCallback, useEffect, useState } from 'react';
import api, { errorMessage } from '../../api/client';
import Logo from '../../components/Logo';
import AdminTabs from './AdminTabs';

/** 전체 회원에게 알림 보내기 (알림함 + 휴대폰 푸시) */
export default function AdminBroadcast() {
  const [f, setF] = useState({ title: '', body: '', link: '' });
  const [msg, setMsg] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [push, setPush] = useState(null);

  // 휴대폰 푸시 상태 + 마지막 발송 결과 (푸시가 안 올 때 원인 확인용)
  const loadPush = useCallback(() => {
    api.get('/admin/push-status').then((r) => setPush(r.data)).catch(() => setPush(null));
  }, []);
  useEffect(() => { loadPush(); }, [loadPush]);

  const send = async () => {
    if (!window.confirm('활동 중인 전체 회원에게 알림을 보낼까요?')) return;
    setBusy(true);
    setError('');
    setMsg('');
    try {
      const { data } = await api.post('/admin/broadcast', f);
      setMsg(data.message);
      setF({ title: '', body: '', link: '' });
      // 푸시는 뒤에서 차례로 보내므로 잠시 뒤 결과를 다시 읽음
      setTimeout(loadPush, 4000);
      setTimeout(loadPush, 12000);
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <AdminTabs />
      {push && (
        <section className="panel push-status">
          <div className="push-row">
            <b>휴대폰 푸시</b>
            <span className={`tag ${push.enabled ? 'primary' : ''}`}>{push.enabled ? '켜짐' : '꺼짐 (서버 키 없음)'}</span>
          </div>
          <p className="tiny">알림을 켠 기기 {push.devices}대</p>
          {push.last ? (
            <div className="push-last">
              <p>
                지난 발송 {new Date(push.last.at).toLocaleString('ko-KR', { timeZone: 'Asia/Seoul', month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit' })}
                {' · '}{(push.last.millis / 1000).toFixed(1)}초
              </p>
              <p>
                기기 {push.last.devices}대 중 <b className="ok">성공 {push.last.ok}</b>
                {push.last.expired > 0 && <> · 만료 {push.last.expired}</>}
                {push.last.failed > 0 && <> · <b className="bad">실패 {push.last.failed}</b></>}
              </p>
              {push.last.failed > 0 && (
                <p className="tiny">
                  {Object.entries(push.last.failCodes).map(([k, v]) => `${k} ×${v}`).join(', ')}
                  {push.last.sample && <><br />{push.last.sample}</>}
                </p>
              )}
            </div>
          ) : <p className="tiny">서버가 다시 켜진 뒤로 보낸 푸시가 없어요.</p>}
        </section>
      )}
      <section className="panel">
        <div className="field"><label>제목</label><input className="input" maxLength={100} value={f.title} placeholder="예: 이번 주 공식일정은 2번 방이에요" onChange={(e) => setF({ ...f, title: e.target.value })} /></div>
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
          <Logo size={36} />
          <div><b>📣 {f.title || '제목'}</b><br /><small>{f.body || '내용'}</small></div>
        </div>
        {msg && <p className="success">{msg}</p>}
        {error && <p className="error">{error}</p>}
        <button className="btn btn-primary btn-block" style={{ marginTop: 14 }} onClick={send} disabled={busy || !f.title.trim()}>전체에게 보내기</button>
      </section>
    </>
  );
}
