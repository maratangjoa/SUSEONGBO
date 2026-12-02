import Frog from '../../components/Frog';
import './Auth.css';

export default function AuthLayout({ title, sub, children, big = false }) {
  return (
    <div className="auth">
      <div className="auth-hero">
        <div className="auth-pad" />
        <Frog size={big ? 120 : 80} mood={big ? 'happy' : 'wink'} />
        <h1>{title}</h1>
        {sub && <p>{sub}</p>}
      </div>
      <div className="auth-card">{children}</div>
      <p className="auth-foot">© 2026 수성보 · 수원 성인 보드게임</p>
    </div>
  );
}
