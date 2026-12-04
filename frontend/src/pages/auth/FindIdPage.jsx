import { useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../../api/client';
import AuthLayout from './AuthLayout';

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
      setResult(data.message);
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <AuthLayout title="아이디 찾기">
      <form onSubmit={submit}>
        <div className="field"><label>이름</label><input className="input" value={name} onChange={(e) => setName(e.target.value)} /></div>
        <div className="field"><label>가입한 이메일</label><input type="email" className="input" autoCapitalize="none" value={email} onChange={(e) => setEmail(e.target.value)} /></div>
        {result && <div className="result"><p className="muted">📮 메일함을 확인해 주세요 (스팸함 포함)</p><b className="result-msg">{result}</b></div>}
        {error && <p className="error">{error}</p>}
        <button className="btn btn-primary btn-block" disabled={!name || !email}>찾기</button>
        <div className="auth-links"><Link to="/login">로그인</Link><Link to="/reset-password">비밀번호 재설정</Link></div>
      </form>
    </AuthLayout>
  );
}
