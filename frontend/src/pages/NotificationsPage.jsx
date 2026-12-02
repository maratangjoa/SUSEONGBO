import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import Frog from '../components/Frog';
import Icon from '../components/Icon';
import useInstall from '../hooks/useInstall';
import usePush from '../hooks/usePush';
import { timeAgo } from '../utils/format';
import './NotificationsPage.css';

const TYPE_ICON = {
  MEETUP_CREATED: ['dice', 'water'], MEETUP_UPDATED: ['edit', 'water'], MEETUP_CANCELED: ['x', 'danger'],
  MEETUP_APPLIED: ['users', 'belly'], MEETUP_APPROVED: ['check', 'frog'], MEETUP_REJECTED: ['x', 'danger'],
  OFFICIAL_CREATED: ['calendar', 'frog'], OFFICIAL_UPDATED: ['edit', 'frog'], BROADCAST: ['megaphone', 'lotus'],
};

const PUSH_TEXT = {
  loading: '확인 중…',
  on: '이 기기로 알림을 받고 있어요',
  off: '이 기기에서 알림이 꺼져 있어요',
  denied: '브라우저에서 알림이 차단돼 있어요. 사이트 설정에서 알림을 허용해 주세요.',
  'server-off': '서버에 푸시 키가 아직 설정되지 않았어요. (알림함은 정상)',
  'ios-install': '아이폰·아이패드는 먼저 홈 화면에 추가해야 알림을 받을 수 있어요.',
  unsupported: '이 브라우저는 푸시 알림을 지원하지 않아요.',
};

export default function NotificationsPage() {
  const navigate = useNavigate();
  const push = usePush();
  const install = useInstall();
  const [list, setList] = useState(null);
  const [error, setError] = useState('');

  const load = () => api.get('/notifications').then((r) => setList(r.data)).catch((e) => setError(errorMessage(e)));
  useEffect(() => {
    load();
  }, []);

  const open = async (n) => {
    if (!n.read) {
      await api.patch(`/notifications/${n.id}/read`).catch(() => {});
      window.dispatchEvent(new Event('ssb:unread'));
    }
    if (n.link) navigate(n.link);
    else load();
  };
  const readAll = async () => {
    await api.patch('/notifications/read-all');
    window.dispatchEvent(new Event('ssb:unread'));
    load();
  };

  return (
    <>
      <div className="between"><h1 className="page-title">알림</h1>
        {list?.some((n) => !n.read) && <button className="btn btn-sm btn-ghost" onClick={readAll}>모두 읽음</button>}
      </div>

      <section className="panel push-card">
        <div className="between">
          <div>
            <b>휴대폰 알림</b>
            <p className="muted">{PUSH_TEXT[push.status]}</p>
          </div>
          {(push.status === 'on' || push.status === 'off') && (
            <label className="switch">
              <input type="checkbox" checked={push.status === 'on'} onChange={(e) => (e.target.checked ? push.enable() : push.disable())} />
              <span />
            </label>
          )}
        </div>
        {push.error && <p className="error">{push.error}</p>}
        {install.canPrompt && (
          <button className="btn btn-ink btn-block" style={{ marginTop: 12 }} onClick={install.prompt}>
            <Icon name="download" size={18} /> 앱으로 설치하기
          </button>
        )}
        {(install.needsManual || push.status === 'ios-install') && (
          <ol className="ios-guide">
            <li>Safari 아래쪽 <b>공유 버튼(□↑)</b>을 눌러요</li>
            <li><b>홈 화면에 추가</b>를 눌러요</li>
            <li>홈 화면의 수성보 개구리 아이콘으로 열고 여기서 알림을 켜요</li>
          </ol>
        )}
      </section>

      {error && <p className="error">{error}</p>}
      {!list && !error && <div className="loading">불러오는 중…</div>}
      {list?.length === 0 && <div className="empty"><Frog size={72} mood="sleepy" dice={false} />아직 알림이 없어요. 조용한 연못이네요.</div>}
      <ul className="noti-list">
        {list?.map((n) => {
          const [icon, tone] = TYPE_ICON[n.type] || ['bell', 'frog'];
          return (
            <li key={n.id}>
              <button className={`noti ${n.read ? '' : 'unread'}`} onClick={() => open(n)}>
                <span className={`noti-icon ${tone}`}><Icon name={icon} size={18} /></span>
                <span className="noti-text">
                  <b>{n.title}</b>
                  {n.body && <span>{n.body}</span>}
                  <small>{timeAgo(n.createdAt)}</small>
                </span>
                {!n.read && <i className="noti-dot" />}
              </button>
            </li>
          );
        })}
      </ul>
    </>
  );
}
