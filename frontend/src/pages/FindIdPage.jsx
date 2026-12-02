import { useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import './AuthPages.css';

export default function FindIdPage() {
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [result, setResult] = useState('');
  const [error, setError] = useState('');

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setResult('');
    try {
      const { data } = await api.post('/auth/find-id', { name: name.trim(), email: email.trim() });
      setResult(data.maskedLoginId);
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <div className="auth-page">
      <h1 className="auth-title">아이디 찾기</h1>
      <form className="card" onSubmit={submit}>
        <div className="field">
          <label>이름</label>
          <input className="input" value={name} onChange={(e) => setName(e.target.value)} />
        </div>
        <div className="field">
          <label>가입한 이메일</label>
          <input type="email" className="input" autoCapitalize="none" value={email} onChange={(e) => setEmail(e.target.value)} />
        </div>
        {error && <p className="error-text">{error}</p>}
        {result && (
          <div className="result-box">
            <p className="muted" style={{ margin: '0 0 6px' }}>회원님의 아이디</p>
            <b>{result}</b>
          </div>
        )}
        <button className="btn btn-primary btn-block" disabled={!name || !email}>아이디 찾기</button>
        <div className="auth-links">
          <Link to="/login">로그인</Link>
          <Link to="/reset-password">비밀번호 재설정</Link>
        </div>
      </form>
    </div>
  );
}
