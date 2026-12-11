import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Vote, CalendarClock, CheckCircle2, ArrowRight } from 'lucide-react';
import { voterApi } from '../../api/endpoints';
import { getErrorMessage } from '../../api/httpClient';
import { StatusBadge } from '../../components/CommonUi';

export default function VoterDashboardPage() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    voterApi
      .dashboard()
      .then(setData)
      .catch((err) => setError(getErrorMessage(err)));
  }, []);

  if (error) return <div className="alert alert-danger">{error}</div>;
  if (!data) return <div className="card">Loading your dashboard...</div>;

  return (
    <div style={{ display: 'grid', gap: 24 }}>
      <div
        className="card"
        style={{
          background: 'linear-gradient(135deg, #4318ff 0%, #111c44 100%)',
          color: '#fff',
          padding: '28px 26px',
          border: 'none',
        }}
      >
        <div style={{ fontSize: '0.82rem', textTransform: 'uppercase', letterSpacing: '0.06em', color: '#c7d2fe', fontWeight: 700 }}>
          Welcome Back
        </div>
        <h2 style={{ margin: '6px 0 8px', fontSize: '1.65rem' }}>{data.voterName}</h2>
        <div style={{ fontSize: '0.94rem', color: '#e2e8f0' }}>
          Enrollment Number: <strong>{data.enrollmentNumber}</strong>
        </div>
      </div>

      <div className="grid-stats">
        <div className="stat-card">
          <div className="stat-icon" style={{ background: '#ecfdf5', color: '#059669' }}>
            <Vote size={22} />
          </div>
          <div>
            <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', fontWeight: 600 }}>Open Polls</div>
            <div style={{ fontSize: '1.65rem', fontWeight: 800, color: 'var(--navy)' }}>{data.openPollsCount}</div>
          </div>
        </div>
        <div className="stat-card">
          <div className="stat-icon" style={{ background: '#eef2ff', color: '#4318ff' }}>
            <CalendarClock size={22} />
          </div>
          <div>
            <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', fontWeight: 600 }}>Upcoming Polls</div>
            <div style={{ fontSize: '1.65rem', fontWeight: 800, color: 'var(--navy)' }}>{data.upcomingPollsCount}</div>
          </div>
        </div>
        <div className="stat-card">
          <div className="stat-icon" style={{ background: '#e0f2fe', color: '#0284c7' }}>
            <CheckCircle2 size={22} />
          </div>
          <div>
            <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', fontWeight: 600 }}>Polls Voted In</div>
            <div style={{ fontSize: '1.65rem', fontWeight: 800, color: 'var(--navy)' }}>{data.votesCastCount}</div>
          </div>
        </div>
      </div>

      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
          <h3 style={{ margin: 0 }}>Open Polls Available Now</h3>
          <Link to="/voter/polls" className="btn btn-outline btn-sm">View All Polls</Link>
        </div>
        {data.activePolls.length === 0 ? (
          <p style={{ color: 'var(--text-muted)' }}>There are no active polls at the moment.</p>
        ) : (
          <div className="grid-cards">
            {data.activePolls.map((poll) => (
              <div key={poll.id} className="card card-interactive" style={{ boxShadow: 'none' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
                  <StatusBadge status={poll.status} />
                  {poll.hasVoted && <span className="badge badge-open">Voted</span>}
                </div>
                <h4 style={{ margin: '6px 0', fontSize: '1.08rem' }}>{poll.title}</h4>
                <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem', margin: '0 0 16px' }}>
                  {poll.category} • {poll.contestantCount} contestants
                </p>
                <Link to={`/voter/polls/${poll.id}`} className="btn btn-primary btn-sm">
                  {poll.hasVoted ? 'View Details' : 'Vote Now'} <ArrowRight size={14} />
                </Link>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
