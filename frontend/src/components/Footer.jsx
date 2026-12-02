import { useState } from 'react';
import { useAuth } from '../auth/AuthContext';
import WithdrawModal from './WithdrawModal';
import './Footer.css';

/** 모든 화면 하단 공통 정보 */
export default function Footer() {
  const { member } = useAuth();
  const [open, setOpen] = useState(false);
  return (
    <footer className="footer">
      <p className="footer-line">
        모임 전용 독립 웹앱 · 카카오톡 계정 연동 없음
        {member && member.role !== 'OWNER' && (
          <button className="footer-link" onClick={() => setOpen(true)}>회원 탈퇴</button>
        )}
      </p>
      <p className="footer-made">Made by MDG</p>
      <p className="footer-copy">© 2026 MDG. All rights reserved.</p>
      {open && <WithdrawModal onClose={() => setOpen(false)} />}
    </footer>
  );
}
