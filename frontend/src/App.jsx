import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { useAuth } from './auth/AuthContext';
import AppShell from './components/AppShell';
import Logo from './components/Logo';
import LoginPage from './pages/auth/LoginPage';
import SignupPage from './pages/auth/SignupPage';
import ResetPasswordPage from './pages/auth/ResetPasswordPage';
import HomePage from './pages/HomePage';
import CalendarPage from './pages/CalendarPage';
import MeetupsPage from './pages/MeetupsPage';
import MeetupDetailPage from './pages/MeetupDetailPage';
import MeetupFormPage from './pages/MeetupFormPage';
import NotificationSettingsPage from './pages/NotificationSettingsPage';
import NotificationsPage from './pages/NotificationsPage';
import MePage from './pages/MePage';
import ProfileEditPage from './pages/ProfileEditPage';
import MySchedulesPage from './pages/MySchedulesPage';
import MembersPage from './pages/MembersPage';
import NoticeListPage from './pages/NoticeListPage';
import NoticeDetailPage from './pages/NoticeDetailPage';
import NoticeFormPage from './pages/NoticeFormPage';
import AdminDashboard from './pages/admin/AdminDashboard';
import AdminMembers from './pages/admin/AdminMembers';
import AdminOfficials from './pages/admin/AdminOfficials';
import AdminMeetups from './pages/admin/AdminMeetups';
import AdminBroadcast from './pages/admin/AdminBroadcast';
import AdminAttendance from './pages/admin/AdminAttendance';
import MyGamesPage from './pages/MyGamesPage';
import GameNotesPage from './pages/GameNotesPage';
import MyAttendancePage from './pages/MyAttendancePage';

const Splash = () => (
  <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
    <Logo size={64} />
  </div>
);

/** 로그인 필요. nav=false 면 하단 탭 없이 뒤로가기 화면, manager 면 방장·부방장만 */
function Private({ children, nav = true, title, manager = false, tabs }) {
  const { member, loading, isManager } = useAuth();
  const location = useLocation();
  if (loading) return <Splash />;
  if (!member) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  if (manager && !isManager) return <Navigate to="/" replace />;
  return <AppShell nav={nav} title={title} tabs={tabs ?? nav}>{children}</AppShell>;
}

function Public({ children }) {
  const { member, loading } = useAuth();
  if (loading) return <Splash />;
  return member ? <Navigate to="/" replace /> : children;
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<Public><LoginPage /></Public>} />
      <Route path="/signup" element={<Public><SignupPage /></Public>} />
      <Route path="/reset-password" element={<Public><ResetPasswordPage /></Public>} />

      <Route path="/" element={<Private><HomePage /></Private>} />
      <Route path="/calendar" element={<Private><CalendarPage /></Private>} />
      <Route path="/meetups" element={<Private><MeetupsPage /></Private>} />
      <Route path="/notifications" element={<Private><NotificationsPage /></Private>} />
      <Route path="/notifications/settings" element={<Private><NotificationSettingsPage /></Private>} />
      <Route path="/me" element={<Private><MePage /></Private>} />

      <Route path="/meetups/new" element={<Private nav={false} title="벙 열기"><MeetupFormPage /></Private>} />
      <Route path="/meetups/:id" element={<Private nav={false} title="벙"><MeetupDetailPage /></Private>} />
      <Route path="/meetups/:id/edit" element={<Private nav={false} title="벙 수정"><MeetupFormPage /></Private>} />
      <Route path="/me/edit" element={<Private nav={false} title="내 정보"><ProfileEditPage /></Private>} />
      <Route path="/me/schedules" element={<Private nav={false} title="내 정보"><MySchedulesPage /></Private>} />
      <Route path="/me/games" element={<Private nav={false} title="내 정보"><MyGamesPage /></Private>} />
      <Route path="/me/notes" element={<Private nav={false} title="내 정보"><GameNotesPage /></Private>} />
      <Route path="/me/attendance" element={<Private nav={false} title="내 정보"><MyAttendancePage /></Private>} />
      <Route path="/members" element={<Private nav={false}><MembersPage /></Private>} />
      <Route path="/notices" element={<Private nav={false}><NoticeListPage /></Private>} />
      <Route path="/notices/new" element={<Private nav={false} title="공지" manager><NoticeFormPage /></Private>} />
      <Route path="/notices/:id" element={<Private nav={false} title="공지"><NoticeDetailPage /></Private>} />
      <Route path="/notices/:id/edit" element={<Private nav={false} title="공지" manager><NoticeFormPage /></Private>} />

      <Route path="/admin" element={<Private nav={false} tabs manager><AdminDashboard /></Private>} />
      <Route path="/admin/members" element={<Private nav={false} tabs manager><AdminMembers /></Private>} />
      <Route path="/admin/attendance" element={<Private nav={false} tabs manager><AdminAttendance /></Private>} />
      <Route path="/admin/officials" element={<Private nav={false} tabs manager><AdminOfficials /></Private>} />
      <Route path="/admin/meetups" element={<Private nav={false} tabs manager><AdminMeetups /></Private>} />
      <Route path="/admin/broadcast" element={<Private nav={false} tabs manager><AdminBroadcast /></Private>} />

      <Route path="/days/:date" element={<Navigate to="/calendar" replace />} />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
