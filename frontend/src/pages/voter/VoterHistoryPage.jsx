import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { voterApi } from '../../api/endpoints';
import { getErrorMessage } from '../../api/httpClient';
import { StatusBadge } from '../../components/CommonUi';

export default function VoterHistoryPage() {
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    voterApi
      .votingHistory()
      .then(setHistory)
      .catch((err) => setError(getErrorMessage(err)))
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <div className="card">Loading participation history...</div>;
  if (error) return <div className="alert alert-danger">{error}</div>;

  return (
    <div className="card">
      <h3 style={{ marginTop: 0 }}>My Voting History</h3>
      <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem' }}>
        A record of the campus competitions you have participated in.
      </p>

      {history.length === 0 ? (
        <p style={{ color: 'var(--text-muted)' }}>You have not voted in any polls yet.</p>
      ) : (
        <div className="table-wrapper">
          <table>
            <thead>
              <tr>
                <th>Poll</th>
                <th>Category</th>
                <th>Poll Status</th>
                <th>Participation</th>
                <th>Submitted At</th>
                <th>Details</th>
              </tr>
            </thead>
            <tbody>
              {history.map((item) => (
                <tr key={item.pollId}>
                  <td style={{ fontWeight: 600 }}>{item.pollTitle}</td>
                  <td>{item.category}</td>
                  <td><StatusBadge status={item.pollStatus} /></td>
                  <td><span className="badge badge-open">{item.participationStatus}</span></td>
                  <td>{new Date(item.submittedAt).toLocaleString()}</td>
                  <td>
                    <Link to={`/voter/polls/${item.pollId}`} className="btn btn-outline btn-sm">
                      View Poll
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
