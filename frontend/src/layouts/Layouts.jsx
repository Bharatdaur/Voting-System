import React from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import { Award, LogOut } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export function PublicLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  return (
    <div style={{ minHeight: '100vh', display: 'flex', flexDirection: 'column' }}>
      <header className="public-header">
        <Link
          to="/"
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: 10,
            fontWeight: 800,
            fontSize: '1.18rem',
            color: 'var(--navy)',
            textDecoration: 'none',
          }}
        >
          <span
            style={{
              width: 36,
              height: 36,
              borderRadius: 10,
              background: 'linear-gradient(135deg, #4318ff, #0ea5e9)',
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: '#fff',
            }}
          >
            <Award size={20} />
          </span>
          <span>CampusVote</span>
        </Link>
        <nav className="public-nav">
          <Link to="/about" style={{ color: 'var(--text)', fontWeight: 600, fontSize: '0.94rem' }}>
            About
          </Link>
          {user ? (
            <>
              <Link to={user.role === 'ADMIN' ? '/admin' : '/voter'} className="btn btn-primary btn-sm">
                Open Dashboard
              </Link>
              <button type="button" onClick={handleLogout} className="btn btn-outline btn-sm">
                Sign Out
              </button>
            </>
          ) : (
            <>
              <Link to="/login" className="btn btn-outline btn-sm">
                Sign In
              </Link>
              <Link to="/register" className="btn btn-primary btn-sm">
                Voter Register
              </Link>
            </>
          )}
        </nav>
      </header>
      <main style={{ flex: 1 }}>
        <Outlet />
      </main>
      <footer
        style={{
          background: '#fff',
          borderTop: '1px solid var(--border)',
          padding: '20px 28px',
          textAlign: 'center',
          fontSize: '0.86rem',
          color: 'var(--text-muted)',
        }}
      >
        CampusVote — Online Voting System for College Selection Competitions
      </footer>
    </div>
  );
}

export function DashboardLayout({ title, links }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  const initials = (user?.fullName || 'U')
    .split(' ')
    .map((part) => part[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="sidebar-brand">
          <span
            style={{
              width: 34,
              height: 34,
              borderRadius: 10,
              background: 'linear-gradient(135deg, #4318ff, #0ea5e9)',
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: '#fff',
            }}
          >
            <Award size={18} />
          </span>
          <span>CampusVote</span>
        </div>
        <nav className="sidebar-nav">
          {links.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              className={({ isActive }) => `sidebar-link ${isActive ? 'active' : ''}`}
            >
              <item.icon size={18} />
              <span>{item.label}</span>
            </NavLink>
          ))}
        </nav>
        <button
          type="button"
          onClick={handleLogout}
          className="btn btn-outline"
          style={{
            marginTop: 18,
            background: 'rgba(255,255,255,0.08)',
            color: '#fff',
            borderColor: 'rgba(255,255,255,0.16)',
          }}
        >
          <LogOut size={16} />
          <span>Sign Out</span>
        </button>
      </aside>
      <div className="main-area">
        <header className="topbar">
          <div>
            <div style={{ fontSize: '0.76rem', fontWeight: 700, textTransform: 'uppercase', color: 'var(--primary)', letterSpacing: '0.05em' }}>
              {user?.role === 'ADMIN' ? 'Competition Administration' : 'Student Voting Portal'}
            </div>
            <h2 style={{ margin: 0, fontSize: '1.22rem', color: 'var(--navy)' }}>{title}</h2>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
            <div style={{ textAlign: 'right' }}>
              <div style={{ fontWeight: 700, fontSize: '0.92rem' }}>{user?.fullName}</div>
              <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>{user?.email}</div>
            </div>
            <div
              style={{
                width: 40,
                height: 40,
                borderRadius: '50%',
                background: 'linear-gradient(135deg, #4318ff, #0ea5e9)',
                color: '#fff',
                fontWeight: 700,
                fontSize: '0.86rem',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
              }}
            >
              {initials}
            </div>
          </div>
        </header>
        <div className="content-container">
          <Outlet />
        </div>
      </div>
    </div>
  );
}
