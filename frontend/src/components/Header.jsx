import { Link, NavLink } from 'react-router-dom';
import './Header.css';

export default function Header() {
  return (
    <header className="header">
      <Link to="/" className="header-logo">
        <span className="header-pill">SSB</span>
        <span className="header-sub">scheduler</span>
      </Link>
      <nav className="header-nav">
        <NavLink to="/notices" className="header-link">📢 공지</NavLink>
        <NavLink to="/me" className="header-link">🙂 내 정보</NavLink>
      </nav>
    </header>
  );
}
