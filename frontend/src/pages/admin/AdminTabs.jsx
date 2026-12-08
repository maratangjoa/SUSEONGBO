import { NavLink } from 'react-router-dom';
import { useAuth } from '../../auth/AuthContext';
import Icon from '../../components/Icon';
import { ROLE_LABEL } from '../../utils/format';
import './Admin.css';

const TABS = [
  { to: '/admin', label: '한눈에', end: true },
  { to: '/admin/members', label: '회원' },
  { to: '/admin/attendance', label: '노쇼 신고' },
  { to: '/admin/officials', label: '공식일정 현황' },
  { to: '/admin/meetups', label: '벙' },
  { to: '/admin/broadcast', label: '알림 보내기' },
];

export default function AdminTabs() {
  const { member } = useAuth();
  return (
    <>
      <div className="admin-head">
        <Icon name="shield" size={26} />
        <div>
          <h1>관리자</h1>
          <p>{member.name} · {ROLE_LABEL[member.role]}</p>
        </div>
      </div>
      <nav className="admin-tabs">
        {TABS.map((t) => <NavLink key={t.to} to={t.to} end={t.end}>{t.label}</NavLink>)}
      </nav>
    </>
  );
}
