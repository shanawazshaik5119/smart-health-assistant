import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { AlertCircle, ArrowRight, Activity } from 'lucide-react';
import { extractApiError } from '../services/api';

const RegisterPage = () => {
  const [formData, setFormData] = useState({ username: '', email: '', fullName: '', password: '' });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const { register } = useAuth();
  const navigate = useNavigate();

  const handleChange = (e) => setFormData({ ...formData, [e.target.name]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (!formData.username.trim() || !formData.email.trim() || !formData.fullName.trim() || !formData.password) {
      setError('All fields are required.');
      return;
    }
    if (!/^[a-zA-Z0-9._-]{3,50}$/.test(formData.username.trim())) {
      setError('Username must be 3–50 characters (letters, numbers, dots, underscores, hyphens).');
      return;
    }
    if (formData.password.length < 8) {
      setError('Password must contain at least 8 characters.');
      return;
    }
    try {
      setLoading(true);
      await register({ username: formData.username.trim(), email: formData.email.trim(), fullName: formData.fullName.trim(), password: formData.password });
      navigate('/app');
    } catch (err) {
      setError(extractApiError(err, 'Registration failed. Please check your information.'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', minHeight: '100vh', background: 'var(--bg)', padding: '24px' }}>
      <div className="card" style={{ width: '100%', maxWidth: '460px', padding: '36px', boxShadow: '0 10px 25px rgba(0,0,0,0.08)' }}>
        <div style={{ textAlign: 'center', marginBottom: '24px' }}>
          <div style={{ width: '52px', height: '52px', borderRadius: '12px', background: 'var(--brand)', color: '#fff', display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 14px' }}>
            <Activity size={28} aria-hidden="true" />
          </div>
          <h1 style={{ fontSize: '1.45rem', fontWeight: 800, margin: 0 }}>Create Patient Account</h1>
          <p style={{ color: 'var(--muted)', fontSize: '0.85rem', marginTop: '6px' }}>Smart Health Companion (SHC) Registration</p>
        </div>

        {error && (
          <div className="alert danger" role="alert" style={{ display: 'flex', alignItems: 'center', gap: '8px', marginBottom: '16px' }}>
            <AlertCircle size={16} aria-hidden="true" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}>
          <div>
            <label htmlFor="reg-fullname" style={{ display: 'block', fontSize: '0.85rem', fontWeight: 600, marginBottom: '6px' }}>Full Name</label>
            <input id="reg-fullname" type="text" name="fullName" autoComplete="name" placeholder="Your full name" value={formData.fullName} onChange={handleChange} style={{ width: '100%' }} required />
          </div>
          <div>
            <label htmlFor="reg-username" style={{ display: 'block', fontSize: '0.85rem', fontWeight: 600, marginBottom: '6px' }}>Username</label>
            <input id="reg-username" type="text" name="username" autoComplete="username" placeholder="3-50 chars (e.g. jane_doe)" value={formData.username} onChange={handleChange} style={{ width: '100%' }} required />
          </div>
          <div>
            <label htmlFor="reg-email" style={{ display: 'block', fontSize: '0.85rem', fontWeight: 600, marginBottom: '6px' }}>Email</label>
            <input id="reg-email" type="email" name="email" autoComplete="email" placeholder="name@example.com" value={formData.email} onChange={handleChange} style={{ width: '100%' }} required />
          </div>
          <div>
            <label htmlFor="reg-password" style={{ display: 'block', fontSize: '0.85rem', fontWeight: 600, marginBottom: '6px' }}>Password</label>
            <input id="reg-password" type="password" name="password" autoComplete="new-password" placeholder="Minimum 8 characters" minLength={8} value={formData.password} onChange={handleChange} style={{ width: '100%' }} required />
          </div>
          <button type="submit" className="btn" disabled={loading} style={{ justifyContent: 'center', padding: '12px', fontWeight: 700, marginTop: '6px' }}>
            {loading ? 'Creating Account...' : 'Register Patient'}
            {!loading && <ArrowRight size={16} aria-hidden="true" />}
          </button>
        </form>

        <div style={{ marginTop: '22px', textAlign: 'center', fontSize: '0.85rem', color: 'var(--muted)', borderTop: '1px solid var(--border)', paddingTop: '14px' }}>
          Already have an account? <Link to="/login" style={{ color: 'var(--brand)', fontWeight: 600 }}>Sign in</Link>
        </div>
      </div>
    </div>
  );
};

export default RegisterPage;
