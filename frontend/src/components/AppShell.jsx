import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import useInstall from '../hooks/useInstall';
import useUnread from '../hooks/useUnread';
import Logo from './Logo';
import Icon from './Icon';
import NotificationPrompt from './NotificationPrompt';
import Tutorial from './Tutorial';
import './AppShell.css';

const TABS = [
  { to: '/', icon: 'home', label: '홈', end: true },
  { to: '/calendar', icon: 'calendar', label: '캘린더' },
  { to: '/meetups', icon: 'dice', label: '벙' },
  { to: '/notifications', icon: 'bell', label: '알림' },
  { to: '/me', icon: 'user', label: '내 정보' },
];

/**
 * 공통 화면 틀
 * - nav=true: 상단 로고바 + 하단 탭 (메인 화면들)
 * - nav=false: 뒤로가기 바만 (상세·작성 화면)
 * - tabs: 하단 탭 표시 여부 (기본은 nav 와 같음). 관리자 화면은 뒤로가기 바 + 하단 탭
 */
export default function AppShell({ children, nav = true, title, tabs = nav }) {
  const { member, isManager } = useAuth();
  const unread = useUnread(Boolean(member));
  const install = useInstall();
  const navigate = useNavigate();

  return (
    <>
      <header className="topbar">
        {nav ? (
          <Link to="/" className="brand">
            <Logo size={34} />
            <span className="brand-text">
              <b>수성보</b>
              <small>수원 성인 보드게임</small>
            </span>
          </Link>
        ) : (
          <button className="topbar-back" onClick={() => navigate(-1)}>
            <Icon name="left" />
            <span>{title || '뒤로'}</span>
          </button>
        )}
        <div className="topbar-actions">
          {install.canPrompt && (
            <button className="topbar-install" onClick={install.prompt}>
              <Icon name="download" size={16} /> 앱 설치
            </button>
          )}
          {isManager && (
            <Link to="/admin" className="icon-btn" aria-label="관리자 페이지"><Icon name="shield" /></Link>
          )}
        </div>
      </header>

      <main className={`container ${tabs ? '' : 'no-nav'}`}>{children}</main>
      <Tutorial />
      <NotificationPrompt />

      {tabs && (
        <nav className="tabbar">
          <div className="tabbar-inner">
          {TABS.map((t) => (
            <NavLink key={t.to} to={t.to} end={t.end} className="tab">
              <span className="tab-icon">
                <Icon name={t.icon} />
                {t.to === '/notifications' && unread > 0 && (
                  <span className="tab-badge">{unread > 99 ? '99+' : unread}</span>
                )}
              </span>
              <span className="tab-label">{t.label}</span>
            </NavLink>
          ))}
          </div>
        </nav>
      )}
    </>
  );
}
