import React from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { Layers, MessageSquareText, FileText, LogOut, User } from 'lucide-react';

const Navbar = () => {
  const { user, logout, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const isActive = (path) => location.pathname === path;

  return (
    <nav style={{
      display: 'flex',
      alignItems: 'center',
      justifyContent: 'space-between',
      padding: '16px 32px',
      background: 'rgba(15, 23, 42, 0.85)',
      backdropFilter: 'blur(16px)',
      borderBottom: '1px solid rgba(255, 255, 255, 0.08)',
      position: 'sticky',
      top: 0,
      zIndex: 50,
    }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
        <div style={{
          width: '38px',
          height: '38px',
          borderRadius: '10px',
          background: 'linear-gradient(135deg, #4f46e5, #06b6d4)',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          color: '#fff',
        }}>
          <Layers size={22} />
        </div>
        <Link to="/" style={{ fontSize: '1.25rem', fontWeight: 800, letterSpacing: '-0.5px' }}>
          Docu<span className="gradient-text">Sphere</span> <span style={{ fontSize: '0.75rem', padding: '2px 8px', borderRadius: '12px', background: '#312e81', color: '#a5b4fc', marginLeft: '6px' }}>RAG v1.0</span>
        </Link>
      </div>

      {isAuthenticated ? (
        <div style={{ display: 'flex', alignItems: 'center', gap: '24px' }}>
          <div style={{ display: 'flex', gap: '8px' }}>
            <Link
              to="/dashboard"
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: '8px',
                padding: '8px 16px',
                borderRadius: '8px',
                fontSize: '0.9rem',
                fontWeight: 600,
                background: isActive('/dashboard') ? 'rgba(79, 70, 229, 0.15)' : 'transparent',
                color: isActive('/dashboard') ? '#818cf8' : '#94a3b8',
                border: isActive('/dashboard') ? '1px solid rgba(129, 140, 248, 0.3)' : '1px solid transparent',
                transition: 'all 0.2s',
              }}
            >
              <FileText size={18} />
              Knowledge Base
            </Link>

            <Link
              to="/chat"
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: '8px',
                padding: '8px 16px',
                borderRadius: '8px',
                fontSize: '0.9rem',
                fontWeight: 600,
                background: isActive('/chat') ? 'rgba(6, 182, 212, 0.15)' : 'transparent',
                color: isActive('/chat') ? '#38bdf8' : '#94a3b8',
                border: isActive('/chat') ? '1px solid rgba(56, 189, 248, 0.3)' : '1px solid transparent',
                transition: 'all 0.2s',
              }}
            >
              <MessageSquareText size={18} />
              RAG Assistant
            </Link>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: '16px', borderLeft: '1px solid #334155', paddingLeft: '20px' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
              <div style={{
                width: '34px',
                height: '34px',
                borderRadius: '50%',
                background: '#334155',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                color: '#cbd5e1'
              }}>
                <User size={18} />
              </div>
              <div style={{ display: 'flex', flexDirection: 'column' }}>
                <span style={{ fontSize: '0.85rem', fontWeight: 600, color: '#f8fafc' }}>{user?.fullName || user?.username}</span>
                <span style={{ fontSize: '0.7rem', color: '#94a3b8' }}>{user?.email}</span>
              </div>
            </div>

            <button
              onClick={handleLogout}
              title="Sign Out"
              style={{
                background: 'rgba(239, 68, 68, 0.12)',
                border: '1px solid rgba(239, 68, 68, 0.3)',
                color: '#f87171',
                padding: '8px 14px',
                borderRadius: '8px',
                display: 'flex',
                alignItems: 'center',
                gap: '6px',
                fontSize: '0.85rem',
                fontWeight: 600,
              }}
            >
              <LogOut size={16} />
              Sign Out
            </button>
          </div>
        </div>
      ) : (
        <div style={{ display: 'flex', gap: '12px' }}>
          <Link
            to="/login"
            style={{
              padding: '8px 18px',
              borderRadius: '8px',
              fontSize: '0.9rem',
              fontWeight: 600,
              color: '#cbd5e1',
            }}
          >
            Sign In
          </Link>
          <Link
            to="/register"
            style={{
              padding: '8px 18px',
              borderRadius: '8px',
              fontSize: '0.9rem',
              fontWeight: 600,
              background: '#4f46e5',
              color: '#ffffff',
            }}
          >
            Get Started
          </Link>
        </div>
      )}
    </nav>
  );
};

export default Navbar;
