import React from 'react';
import { Link } from 'react-router-dom';
import { Trophy, Users, BarChart3, Sparkles, CheckCircle2, ArrowRight } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';

export default function LandingPage() {
  const { user } = useAuth();

  const steps = [
    { step: '01', title: 'Register Once', desc: 'Create your student account using your college enrollment number and email.' },
    { step: '02', title: 'Explore Competitions', desc: 'Browse open campus polls, contestant profiles, departments, and bios.' },
    { step: '03', title: 'Cast Your Vote', desc: 'Submit one verified vote per competition within the active schedule.' },
    { step: '04', title: 'View Official Results', desc: 'Automatic rankings, winner announcements, and visual vote breakdowns.' },
  ];

  const categories = ['Mr. & Ms. Fresher', 'Best Singer', 'Dance Battle', 'Talent Hunt', 'Department Awards'];

  return (
    <div>
      <section
        style={{
          background: 'radial-gradient(circle at top right, #4318ff 0%, #111c44 55%, #0b1437 100%)',
          color: '#fff',
          padding: '72px 28px',
        }}
      >
        <div
          style={{
            maxWidth: 1140,
            margin: '0 auto',
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fit, minmax(310px, 1fr))',
            gap: 36,
            alignItems: 'center',
          }}
        >
          <div>
            <span
              className="badge"
              style={{
                background: 'rgba(255,255,255,0.14)',
                color: '#e0e7ff',
                marginBottom: 16,
                padding: '6px 14px',
              }}
            >
              <Sparkles size={14} /> CAMPUS SELECTION & COMPETITION PORTAL
            </span>
            <h1 style={{ fontSize: '2.65rem', lineHeight: 1.14, margin: '0 0 18px', fontWeight: 800 }}>
              Fair, Fast & Effortless Campus Voting
            </h1>
            <p style={{ color: '#cbd5e1', fontSize: '1.05rem', marginBottom: 24, maxWidth: 520 }}>
              Say goodbye to paper slips and messy group polls. Vote for your favorite finalists across
              multiple college competitions in seconds with automatic, error-free results.
            </p>

            <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, marginBottom: 28 }}>
              {categories.map((cat) => (
                <span
                  key={cat}
                  style={{
                    fontSize: '0.8rem',
                    fontWeight: 600,
                    padding: '5px 12px',
                    borderRadius: 999,
                    background: 'rgba(255,255,255,0.1)',
                    color: '#e2e8f0',
                  }}
                >
                  {cat}
                </span>
              ))}
            </div>

            <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap' }}>
              {user ? (
                <Link
                  to={user.role === 'ADMIN' ? '/admin' : '/voter'}
                  className="btn"
                  style={{ background: '#fff', color: 'var(--navy)' }}
                >
                  Go to {user.role === 'ADMIN' ? 'Admin Console' : 'Voter Portal'} <ArrowRight size={16} />
                </Link>
              ) : (
                <>
                  <Link to="/register" className="btn" style={{ background: '#fff', color: 'var(--navy)' }}>
                    Register as Voter <ArrowRight size={16} />
                  </Link>
                  <Link
                    to="/login"
                    className="btn"
                    style={{
                      background: 'rgba(255,255,255,0.12)',
                      color: '#fff',
                      borderColor: 'rgba(255,255,255,0.28)',
                    }}
                  >
                    Sign In
                  </Link>
                </>
              )}
              <Link
                to="/about"
                className="btn"
                style={{
                  background: 'transparent',
                  color: '#cbd5e1',
                  borderColor: 'rgba(255,255,255,0.22)',
                }}
              >
                How It Works
              </Link>
            </div>
          </div>

          <div className="card" style={{ color: 'var(--text)', padding: 26 }}>
            <h3 style={{ marginTop: 0, marginBottom: 18, color: 'var(--navy)', fontSize: '1.2rem' }}>
              How Voting Works
            </h3>
            <div style={{ display: 'grid', gap: 14 }}>
              {steps.map((item) => (
                <div
                  key={item.step}
                  style={{
                    display: 'flex',
                    alignItems: 'flex-start',
                    gap: 14,
                    padding: '10px 12px',
                    borderRadius: 12,
                    background: 'var(--surface-muted)',
                  }}
                >
                  <span
                    style={{
                      fontWeight: 800,
                      fontSize: '0.84rem',
                      color: 'var(--primary)',
                      background: 'var(--primary-soft)',
                      padding: '5px 10px',
                      borderRadius: 9,
                      flexShrink: 0,
                    }}
                  >
                    {item.step}
                  </span>
                  <div>
                    <div style={{ fontWeight: 700, fontSize: '0.95rem', color: 'var(--navy)' }}>{item.title}</div>
                    <div style={{ fontSize: '0.84rem', color: 'var(--text-muted)' }}>{item.desc}</div>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      </section>

      <section style={{ maxWidth: 1140, margin: '44px auto', padding: '0 28px' }}>
        <div className="grid-cards">
          <div className="card card-interactive">
            <div className="stat-icon" style={{ background: 'var(--primary-soft)', color: 'var(--primary)', marginBottom: 14 }}>
              <Trophy size={24} />
            </div>
            <h3 style={{ margin: '0 0 8px' }}>Multiple Competitions</h3>
            <p style={{ color: 'var(--text-muted)', margin: 0, fontSize: '0.92rem' }}>
              Run Mr. & Ms. Fresher, Best Singer, Dance Showcase, and departmental awards simultaneously with custom voting windows.
            </p>
          </div>
          <div className="card card-interactive">
            <div className="stat-icon" style={{ background: 'var(--success-soft)', color: 'var(--success)', marginBottom: 14 }}>
              <CheckCircle2 size={24} />
            </div>
            <h3 style={{ margin: '0 0 8px' }}>One Student, One Vote</h3>
            <p style={{ color: 'var(--text-muted)', margin: 0, fontSize: '0.92rem' }}>
              Every registered student can cast a single vote per competition, ensuring fair and transparent campus selection outcomes.
            </p>
          </div>
          <div className="card card-interactive">
            <div className="stat-icon" style={{ background: '#e0f2fe', color: '#0284c7', marginBottom: 14 }}>
              <BarChart3 size={24} />
            </div>
            <h3 style={{ margin: '0 0 8px' }}>Instant Results & Reports</h3>
            <p style={{ color: 'var(--text-muted)', margin: 0, fontSize: '0.92rem' }}>
              Automated vote counting eliminates manual mistakes and delivers clear rankings, tie detection, charts, and downloadable CSV/PDF reports.
            </p>
          </div>
        </div>
      </section>
    </div>
  );
}
