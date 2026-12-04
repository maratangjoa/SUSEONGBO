import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import usePush from '../hooks/usePush';
import Icon from './Icon';
import { isTutorialDone } from './Tutorial';
import './NotificationPrompt.css';

const askedKey = (id) => `ssb_noti_asked_${id}`;
const store = {
  get: (k) => { try { return localStorage.getItem(k); } catch { return '1'; } },
  set: (k) => { try { localStorage.setItem(k, '1'); } catch { /* 무시 */ } },
};

/**
 * 처음 로그인했을 때 한 번: 알림을 켤지 묻고, 알림 설정 위치를 알려준다.
 * 튜토리얼이 있으면 튜토리얼을 닫은 뒤에 뜬다.
 */
export default function NotificationPrompt() {
  const { member } = useAuth();
  const push = usePush();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [done, setDone] = useState(false);

  useEffect(() => {
    if (!member || store.get(askedKey(member.id)) === '1') return undefined;
    if (isTutorialDone(member.id)) {
      setOpen(true);
      return undefined;
    }
    const after = () => setOpen(true);
    window.addEventListener('ssb:tutorial-closed', after, { once: true });
    return () => window.removeEventListener('ssb:tutorial-closed', after);
  }, [member]);

  // 이미 켜져 있으면 묻지 않음
  useEffect(() => {
    if (open && push.status === 'on' && !done) {
      store.set(askedKey(member.id));
      setOpen(false);
    }
  }, [open, push.status, done, member]);

  if (!open || !member || push.status === 'loading') return null;

  const close = () => {
    store.set(askedKey(member.id));
    setOpen(false);
  };

  const turnOn = async () => {
    await push.enable();
    setDone(true);
  };

  const canAsk = push.status === 'off';

  return (
    <div className="np-backdrop" role="dialog" aria-modal="true" aria-label="알림 설정">
      <div className="np-card">
        <div className="np-icon"><Icon name="bell" size={34} /></div>

        {done && push.status === 'on' ? (
          <>
            <h2>알림을 켰어요 🎉</h2>
            <p className="np-lead">이제 앱이 꺼져 있어도 휴대폰으로 알려드려요. 받고 싶지 않은 알림은 종류별로 끌 수 있어요.</p>
          </>
        ) : (
          <>
            <h2>알림을 받으시겠어요?</h2>
            <ul className="np-list">
              <li>🎲 새 벙이 열렸을 때</li>
              <li>✅ 벙 참여가 승인·거절됐을 때</li>
              <li>🚪 참여한 날의 시간·방 번호가 바뀌었을 때</li>
            </ul>
            {push.status === 'ios-install' && (
              <p className="np-warn">아이폰·아이패드는 먼저 Safari 공유 버튼(□↑) → <b>홈 화면에 추가</b> 후, 홈 화면 아이콘으로 열어야 알림을 켤 수 있어요.</p>
            )}
            {push.status === 'denied' && (
              <p className="np-warn">이 브라우저에서 알림이 차단돼 있어요. 주소창 왼쪽 자물쇠 → 사이트 설정 → 알림 <b>허용</b>으로 바꿔 주세요.</p>
            )}
            {(push.status === 'unsupported' || push.status === 'server-off') && (
              <p className="np-warn">이 기기에서는 휴대폰 알림을 쓸 수 없어요. 앱 안 알림함(아래 '알림' 탭)으로 확인할 수 있어요.</p>
            )}
            {push.error && <p className="np-warn">{push.error}</p>}
          </>
        )}

        <div className="np-where">
          <b>알림 설정은 여기서 바꿀 수 있어요</b>
          <ol>
            <li>아래 <span className="np-chip"><Icon name="bell" size={13} /> 알림</span> 탭 → 오른쪽 위 <span className="np-chip">설정</span></li>
            <li><span className="np-chip"><Icon name="user" size={13} /> 내 정보</span> → <span className="np-chip">알림 설정</span></li>
          </ol>
        </div>

        <div className="np-actions">
          {done && push.status === 'on' ? (
            <>
              <button className="btn" onClick={close}>닫기</button>
              <button className="btn btn-primary" onClick={() => { close(); navigate('/notifications/settings'); }}>알림 종류 고르기</button>
            </>
          ) : (
            <>
              <button className="btn" onClick={close}>나중에 할게요</button>
              {canAsk
                ? <button className="btn btn-primary" onClick={turnOn}>알림 켜기</button>
                : <button className="btn btn-primary" onClick={() => { close(); navigate('/notifications/settings'); }}>알림 설정 보기</button>}
            </>
          )}
        </div>
      </div>
    </div>
  );
}
