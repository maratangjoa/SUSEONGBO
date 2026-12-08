import { useEffect, useState } from 'react';
import api, { errorMessage } from '../api/client';
import { LIMIT } from '../utils/limits';
import Icon from './Icon';
import './AttendanceReport.css';

/**
 * 일정이 끝난 뒤(시작 2시간 후 자동 출석) 같은 일정 출석자가 노쇼를 신고하는 칸.
 * type: 'MEETUP'(ref=벙 id) | 'OFFICIAL'(ref=YYYY-MM-DD). 내가 출석하지 않았으면 아무것도 안 보임.
 */
export default function AttendanceReport({ type, refKey }) {
  const [ctx, setCtx] = useState(null);
  const [target, setTarget] = useState(null);
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState('');

  const load = () => api.get('/attendances/context', { params: { type, ref: refKey } })
    .then((r) => setCtx(r.data)).catch(() => setCtx(null));
  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [type, refKey]);

  if (!ctx || !ctx.attended) return null;

  const send = async () => {
    setBusy(true);
    try {
      const { data } = await api.post('/attendances/noshow', { type, ref: String(refKey), memberId: target.memberId, reason });
      setMsg(data.message);
      setTarget(null);
      setReason('');
      load();
    } catch (e) {
      setMsg(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <section className="panel att-report">
      <p className="att-head"><Icon name="check" size={16} /> 출석 완료된 일정이에요</p>
      {!ctx.canReport ? (
        <p className="tiny">노쇼 신고 기간(일정 후 7일)이 지났어요.</p>
      ) : ctx.attendees.length === 0 ? (
        <p className="tiny">함께 출석한 다른 회원이 없어요.</p>
      ) : (
        <>
          <p className="tiny">실제로 오지 않은 사람이 있으면 신고해 주세요. 방장·부방장이 확인 후 출석을 취소해요.</p>
          <ul className="att-list">
            {ctx.attendees.map((a) => (
              <li key={a.memberId}>
                <span className={a.canceled ? 'att-canceled' : ''}>{a.name}</span>
                {a.canceled ? <span className="tag">출석 취소됨</span>
                  : a.reportedByMe ? <span className="tag orange">신고함</span>
                  : <button className="btn btn-sm" onClick={() => { setTarget(a); setMsg(''); }}>노쇼 신고</button>}
              </li>
            ))}
          </ul>
        </>
      )}
      {target && (
        <div className="att-form">
          <b>{target.name}님을 노쇼로 신고할까요?</b>
          <input className="input" placeholder="사유 (선택, 예: 연락 없이 안 옴)" maxLength={LIMIT.reason}
            value={reason} onChange={(e) => setReason(e.target.value)} />
          <div className="row" style={{ justifyContent: 'flex-end' }}>
            <button className="btn btn-sm" onClick={() => setTarget(null)}>취소</button>
            <button className="btn btn-sm btn-danger" disabled={busy} onClick={send}>신고하기</button>
          </div>
        </div>
      )}
      {msg && <p className="tiny att-msg">{msg}</p>}
    </section>
  );
}
