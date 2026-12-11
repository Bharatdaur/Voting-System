import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Vote, PlayCircle, CalendarClock, Award, Users, CheckSquare } from 'lucide-react';
import { adminApi } from '../../api/endpoints';
import { getErrorMessage } from '../../api/httpClient';
import { StatusBadge } from '../../components/CommonUi';

export default function AdminDashboardPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    adminApi
      .dashboard()
      .then(setData)
      .catch((err) => setError(getErrorMessage(err)))
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <div className="card">Loading overview...</div>;
  if (error) return <div className="alert alert-danger">{error}</div>;

  const stats = [
    { label: 'Total Polls', value: data.totalPolls, icon: Vote, bg: '#eef2ff', color: '#4318ff' },
    { label: 'Open Polls', value: data.openPolls, icon: PlayCircle, bg: '#ecfdf5', color: '#059669' },
    { label: 'Scheduled Polls', value: data.scheduledPolls, icon: CalendarClock, bg: '#e0f2fe', color: '#0284c7' },
    { label: 'Contestants', value: data.totalContestants, icon: Award, bg: '#fef3c7', color: '#d97706' },
    { label: 'Active Voters', value: `${data.activeVoters} / ${data.totalVoters}`, icon: Users, bg: '#f3e8ff', color: '#7c3aed' },
    { label: 'Total Votes Cast', value: data.totalBallotsCast, icon: CheckSquare, bg: '#f1f5f9', color: '#111c44' },
  ];

  return (
    <div style={{ display: 'grid', gap: 24 }}>
      <div className="grid-stats">
        {stats.map((s) => (
          <div key={s.label} className="stat-card">
            <div className="stat-icon" style={{ background: s.bg, color: s.color }}>
              <s.icon size={22} />
            </div>
            <div>
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', fontWeight: 600 }}>{s.label}</div>
              <div style={{ fontSize: '1.65rem', fontWeight: 800, color: 'var(--navy)' }}>{s.value}</div>
            </div>
          </div>
        ))}
      </div>

      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
          <h3 style={{ margin: 0 }}>Recent Polls</h3>
          <div style={{ display: 'flex', gap: 10 }}>
            <Link to="/admin/results" className="btn btn-outline btn-sm">View Results</Link>
            <Link to="/admin/polls" className="btn btn-primary btn-sm">Manage Polls</Link>
          </div>
        </div>

        {data.recentPolls.length === 0 ? (
          <p style={{ color: 'var(--text-muted)' }}>No polls created yet.</p>
        ) : (
          <div className="table-wrapper">
            <table>
              <thead>
                <tr>
                  <th>Title</th>
                  <th>Category</th>
                  <th>Status</th>
                  <th>Contestants</th>
                  <th>Turnout</th>
                </tr>
              </thead>
              <tbody>
                {data.recentPolls.map((p) => (
                  <tr key={p.id}>
                    <td style={{ fontWeight: 700 }}>{p.title}</td>
                    <td>{p.category}</td>
                    <td><StatusBadge status={p.status} /></td>
                    <td>{p.contestantCount}</td>
                    <td>{p.participationCount}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
