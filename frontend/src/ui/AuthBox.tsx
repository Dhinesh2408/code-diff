import React, { useState } from 'react';
import axios from 'axios';

export const AuthBox: React.FC = () => {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [mode, setMode] = useState<'login' | 'signup'>('signup');
  const [msg, setMsg] = useState<string | null>(null);

  const submit = async () => {
    setMsg(null);
    try {
      const { data } = await axios.post(`/api/auth/${mode}`, { username, password });
      localStorage.setItem('token', data.token);
      setMsg('Authenticated');
    } catch (e: any) {
      setMsg(e?.response?.data?.error || e?.message || 'Failed');
    }
  };

  const logout = () => {
    localStorage.removeItem('token');
    setMsg('Logged out');
  };

  const token = typeof window !== 'undefined' ? localStorage.getItem('token') : null;

  return (
    <div style={{ display: 'flex', gap: 12, alignItems: 'center', margin: '8px 0 16px 0' }}>
      {!token ? (
        <>
          <select value={mode} onChange={(e) => setMode(e.target.value as any)}>
            <option value="signup">Sign up</option>
            <option value="login">Log in</option>
          </select>
          <input placeholder="username" value={username} onChange={(e) => setUsername(e.target.value)} />
          <input placeholder="password" type="password" value={password} onChange={(e) => setPassword(e.target.value)} />
          <button className="primary" onClick={submit}>Go</button>
        </>
      ) : (
        <>
          <span className="muted">Authenticated</span>
          <button onClick={logout}>Logout</button>
        </>
      )}
      {msg && <span className="muted">{msg}</span>}
    </div>
  );
};


