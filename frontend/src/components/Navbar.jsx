import React from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { Activity, MessageSquareText, FileText, LogOut, LayoutDashboard } from 'lucide-react';

const Navbar = () => {
  const { user, logout, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const handleLogout = () => { logout(); navigate('/login'); };
  const isActive = (path) => location.pathname === path;

  return (
    <nav style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', padding: '12px 24px', background: 'var(--card)', borderBottom: '1px solid var(--border)', position: 'sticky', top: 0, zIndex: 50, flexWrap: 'wrap', gap: '12px' }}>
      <Link to="/app" style={{ display: 'flex', alignItems: 'center', gap: '10px', fontWeight: 800, fontSize: '1.05rem' }}>
        <span style={{ width: '32px', height: '32px', borderRadius: '8px', background: 'var(--brand)', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', color: '#fff' }}>
          <Activity size={18} aria-hidden="true" />
        </span>
        <span>Smart Health Companion <span className="tag" style={{ marginLeft: '4px' }}>SHC</span></span>
      </Link>
      {isAuthenticated && (
        <div style={{ display: 'flex', alignItems: 'center', gap: '10px', flexWrap: 'wrap' }}>
          <Link to="/app" className={`btn small ${isActive('/app') ? '' : 'secondary'}`}><LayoutDashboard size={14} aria-hidden="true" /> Health Hub</Link>
          <Link to="/documents" className={`btn small ${isActive('/documents') ? '' : 'secondary'}`}><FileText size={14} aria-hidden="true" /> Documents</Link>
          <Link to="/chat" className={`btn small ${isActive('/chat') ? '' : 'secondary'}`}><MessageSquareText size={14} aria-hidden="true" /> RAG Chat</Link>
          <span className="small" style={{ paddingLeft: '8px', borderLeft: '1px solid var(--border)' }}>{user?.fullName || user?.username}</span>
          <button onClick={handleLogout} className="btn danger-outline small" aria-label="Sign Out"><LogOut size={14} aria-hidden="true" /> Sign Out</button>
        </div>
      )}
    </nav>
  );
};

export default Navbar;
