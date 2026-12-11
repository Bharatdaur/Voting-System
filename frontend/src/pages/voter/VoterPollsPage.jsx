import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { voterApi } from '../../api/endpoints';
import { getErrorMessage } from '../../api/httpClient';
import { StatusBadge } from '../../components/CommonUi';
import { useToast } from '../../context/ToastContext';

export default function VoterPollsPage() {
  const { addToast } = useToast();
  const [polls, setPolls] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    setLoading(true);
    voterApi
      .listPolls(statusFilter || undefined)
      .then(setPolls)
      .catch((err) => addToast(getErrorMessage(err), 'error'))
      .finally(() => setLoading(false));
  }, [statusFilter, addToast]);

  return (
    <div style={{ display: 'grid', gap: 20 }}>
      <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
        <h3 style={{ margin: 0 }}>Competitions & Polls</h3>
        <select
          className="form-control"
          style={{ width: 200 }}
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
        >
          <option value="">All Available</option>
          <option value="OPEN">Open Now</option>
          <option value="SCHEDULED">Upcoming</option>
          <option value="CLOSED">Closed (Results)</option>
          <option value="ARCHIVED">Archived</option>
        </select>
      </div>

      {loading ? (
        <div className="card">Loading polls...</div>
      ) : polls.length === 0 ? (
        <div className="card">No polls match this filter.</div>
      ) : (
        <div className="grid-cards">
          {polls.map((poll) => (
            <div key={poll.id} className="card">
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
                <StatusBadge status={poll.status} />
                {poll.hasVoted ? (
                  <span className="badge badge-open">Participation Recorded</span>
                ) : (
                  <span className="badge badge-draft">Not Voted</span>
                )}
              </div>
              <h3 style={{ margin: '6px 0' }}>{poll.title}</h3>
              <p style={{ color: 'var(--text-muted)', fontSize: '0.9rem', margin: '0 0 10px' }}>
                {poll.description || poll.category}
              </p>
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', marginBottom: 14 }}>
                Window: {new Date(poll.startTime).toLocaleString()} → {new Date(poll.endTime).toLocaleString()}
              </div>
              <Link to={`/voter/polls/${poll.id}`} className="btn btn-primary btn-sm">
                {poll.status === 'OPEN' && !poll.hasVoted ? 'Open Ballot' : 'View Poll Details'}
              </Link>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
