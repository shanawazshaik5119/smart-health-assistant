import React, { useState } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { KeyRound, User, AlertCircle, ArrowRight, Activity } from 'lucide-react';
import { extractApiError } from '../services/api';

const LoginPage = () => {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const sessionExpired = new URLSearchParams(location.search).get('expired') === '1';

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (!username.trim() || !password) {
      setError('Please provide both username (or email) and password.');
      return;
    }
    try {
      setLoading(true);
      await login(username.trim(), password);
      navigate('/app');
    } catch (err) {
      setError(extractApiError(err, 'Invalid credentials. Please verify your login details.'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', minHeight: '100vh', background: 'var(--bg)', padding: '24px' }}>
      <div className="card" style={{ width: '100%', maxWidth: '440px', padding: '36px', boxShadow: '0 10px 25px rgba(0,0,0,0.08)' }}>
        <div style={{ textAlign: 'center', marginBottom: '28px' }}>
          <div style={{ width: '52px', height: '52px', borderRadius: '12px', background: 'var(--brand)', color: '#fff', display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 14px' }}>
            <Activity size={28} aria-hidden="true" />
          </div>
          <h1 style={{ fontSize: '1.45rem', fontWeight: 800, margin: 0 }}>Smart Health Companion</h1>
          <p style={{ color: 'var(--muted)', fontSize: '0.85rem', marginTop: '6px' }}>Personal Healthcare &amp; Medication Management</p>
          <div style={{ fontSize: '11px', color: 'var(--brand)', fontWeight: 600, marginTop: '4px' }}>G. Pulla Reddy Engineering College · CSE-C13</div>
        </div>

        {sessionExpired && !error && (
          <div className="alert" role="status" style={{ marginBottom: '16px' }}>
            <p>Your session expired. Please sign in again.</p>
          </div>
        )}
        {error && (
          <div className="alert danger" role="alert" style={{ display: 'flex', alignItems: 'center', gap: '8px', marginBottom: '18px' }}>
            <AlertCircle size={16} aria-hidden="true" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
          <div>
            <label htmlFor="login-username" style={{ display: 'block', fontSize: '0.85rem', fontWeight: 600, marginBottom: '6px' }}>Username or Email</label>
            <div className="input-with-icon">
              <User size={16} color="var(--muted)" aria-hidden="true" />
              <input id="login-username" type="text" autoComplete="username" placeholder="Enter your username or email" value={username} onChange={(e) => setUsername(e.target.value)} required />
            </div>
          </div>
          <div>
            <label htmlFor="login-password" style={{ display: 'block', fontSize: '0.85rem', fontWeight: 600, marginBottom: '6px' }}>Password</label>
            <div className="input-with-icon">
              <KeyRound size={16} color="var(--muted)" aria-hidden="true" />
              <input id="login-password" type="password" autoComplete="current-password" placeholder="Enter your password" value={password} onChange={(e) => setPassword(e.target.value)} required />
            </div>
          </div>
          <button type="submit" className="btn" disabled={loading} style={{ justifyContent: 'center', padding: '12px', fontWeight: 700, marginTop: '6px' }}>
            {loading ? 'Authenticating...' : 'Sign In to Health Hub'}
            {!loading && <ArrowRight size={16} aria-hidden="true" />}
          </button>
        </form>

        <div style={{ marginTop: '24px', textAlign: 'center', fontSize: '0.85rem', color: 'var(--muted)', borderTop: '1px solid var(--border)', paddingTop: '16px' }}>
          Need a patient account? <Link to="/register" style={{ color: 'var(--brand)', fontWeight: 600 }}>Register here</Link>
        </div>
      </div>
    </div>
  );
};

export default LoginPage;
