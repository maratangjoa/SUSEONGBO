import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { useAuth } from './auth/AuthContext';
import Footer from './components/Footer';
import Header from './components/Header';
import LoginPage from './pages/LoginPage';
import SignupPage from './pages/SignupPage';
import FindIdPage from './pages/FindIdPage';
import ResetPasswordPage from './pages/ResetPasswordPage';
import HomePage from './pages/HomePage';
import DayDetailPage from './pages/DayDetailPage';
import MeetupDetailPage from './pages/MeetupDetailPage';
import MeetupFormPage from './pages/MeetupFormPage';
import NoticeListPage from './pages/NoticeListPage';
import NoticeDetailPage from './pages/NoticeDetailPage';
import NoticeFormPage from './pages/NoticeFormPage';
import ProfilePage from './pages/ProfilePage';

function RequireAuth({ children }) {
  const { member, loading } = useAuth();
  const location = useLocation();
  if (loading) return <div className="loading">불러오는 중…</div>;
  if (!member) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  return (
    <>
      <Header />
      {children}
    </>
  );
}

function PublicOnly({ children }) {
  const { member, loading } = useAuth();
  if (loading) return <div className="loading">불러오는 중…</div>;
  return member ? <Navigate to="/" replace /> : children;
}

export default function App() {
  const priv = (el) => <RequireAuth>{el}</RequireAuth>;
  const pub = (el) => <PublicOnly>{el}</PublicOnly>;
  return (
    <div className="app-container">
      <Routes>
        <Route path="/login" element={pub(<LoginPage />)} />
        <Route path="/signup" element={pub(<SignupPage />)} />
        <Route path="/find-id" element={pub(<FindIdPage />)} />
        <Route path="/reset-password" element={pub(<ResetPasswordPage />)} />

        <Route path="/" element={priv(<HomePage />)} />
        <Route path="/days/:date" element={priv(<DayDetailPage />)} />
        <Route path="/meetups/new" element={priv(<MeetupFormPage />)} />
        <Route path="/meetups/:id" element={priv(<MeetupDetailPage />)} />
        <Route path="/meetups/:id/edit" element={priv(<MeetupFormPage />)} />
        <Route path="/notices" element={priv(<NoticeListPage />)} />
        <Route path="/notices/new" element={priv(<NoticeFormPage />)} />
        <Route path="/notices/:id" element={priv(<NoticeDetailPage />)} />
        <Route path="/notices/:id/edit" element={priv(<NoticeFormPage />)} />
        <Route path="/me" element={priv(<ProfilePage />)} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
      <Footer />
    </div>
  );
}
