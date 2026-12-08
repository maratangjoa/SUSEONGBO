import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import Icon from '../components/Icon';
import usePush from '../hooks/usePush';
import { timeAgo } from '../utils/format';
import './NotificationsPage.css';

const TYPE_ICON = {
  MEETUP_CREATED: ['dice', 'water'], MEETUP_UPDATED: ['edit', 'water'], MEETUP_CANCELED: ['x', 'danger'],
  MEETUP_APPLIED: ['users', 'accent'], MEETUP_APPROVED: ['check', 'primary'], MEETUP_REJECTED: ['x', 'danger'],
  OFFICIAL_JOINED: ['calendar', 'primary'], OFFICIAL_UPDATED: ['edit', 'primary'], OFFICIAL_CANCELED: ['x', 'danger'], BROADCAST: ['megaphone', 'lotus'],
  DORMANCY_WARNING: ['clock', 'accent'], ATTENDANCE_CANCELED: ['x', 'danger'],
  NOSHOW_REPORTED: ['shield', 'danger'], DORMANT_RELEASE_REQUEST: ['user', 'accent'],
};

export default function NotificationsPage() {
  const navigate = useNavigate();
  const push = usePush();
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
    if (n.link && /^\/(?![\/\\])/.test(n.link)) navigate(n.link); // 앱 안 주소만 이동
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
        <div className="noti-actions">
          {list?.some((n) => !n.read) && <button className="btn btn-sm btn-ghost" onClick={readAll}>모두 읽음</button>}
          <button className="btn btn-sm btn-soft" onClick={() => navigate('/notifications/settings')}>설정</button>
        </div>
      </div>

      {push.status === 'off' && (
        <button className="panel push-nudge" onClick={() => navigate('/notifications/settings')}>
          <Icon name="bell" size={18} /> 이 기기에서 푸시가 꺼져 있어요 · 설정에서 켜기
        </button>
      )}

      {error && <p className="error">{error}</p>}
      {!list && !error && <div className="loading">불러오는 중…</div>}
      {list?.length === 0 && <div className="empty"><Icon name="bell" size={40} />아직 알림이 없어요.</div>}
      <ul className="noti-list">
        {list?.map((n) => {
          const [icon, tone] = TYPE_ICON[n.type] || ['bell', 'primary'];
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
