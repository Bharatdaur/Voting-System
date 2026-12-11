import React, { useEffect, useState } from 'react';
import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid } from 'recharts';
import { Download, Trophy } from 'lucide-react';
import { adminApi } from '../../api/endpoints';
import { getErrorMessage } from '../../api/httpClient';
import { StatusBadge } from '../../components/CommonUi';
import { useToast } from '../../context/ToastContext';

export default function AdminResultsPage() {
  const { addToast } = useToast();
  const [polls, setPolls] = useState([]);
  const [selectedPollId, setSelectedPollId] = useState('');
  const [results, setResults] = useState(null);
  const [participation, setParticipation] = useState(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    adminApi
      .listPolls()
      .then((list) => {
        setPolls(list);
        if (list.length > 0) setSelectedPollId(list[0].id);
      })
      .catch((err) => addToast(getErrorMessage(err), 'error'));
  }, [addToast]);

  useEffect(() => {
    if (!selectedPollId) return;
    setLoading(true);
    Promise.all([
      adminApi.getPollResults(selectedPollId),
      adminApi.getPollParticipation(selectedPollId),
    ])
      .then(([resData, partData]) => {
        setResults(resData);
        setParticipation(partData);
      })
      .catch((err) => addToast(getErrorMessage(err), 'error'))
      .finally(() => setLoading(false));
  }, [selectedPollId, addToast]);

  const handleExport = async (format) => {
    if (!selectedPollId) return;
    try {
      const response = await adminApi.exportPollResults(selectedPollId, format);
      const blob = new Blob([response.data], {
        type: format === 'pdf' ? 'application/pdf' : 'text/csv',
      });
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `poll-results-${selectedPollId}.${format}`;
      link.click();
      window.URL.revokeObjectURL(url);
      addToast(`Exported ${format.toUpperCase()} report.`, 'success');
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  };

  return (
    <div style={{ display: 'grid', gap: 22 }}>
      <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 12 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
          <label style={{ fontWeight: 700 }}>Select Poll:</label>
          <select
            className="form-control"
            style={{ width: 320 }}
            value={selectedPollId}
            onChange={(e) => setSelectedPollId(e.target.value)}
          >
            {polls.map((p) => (
              <option key={p.id} value={p.id}>
                {p.title} ({p.status})
              </option>
            ))}
          </select>
        </div>
        <div style={{ display: 'flex', gap: 10 }}>
          <button type="button" className="btn btn-outline btn-sm" onClick={() => handleExport('csv')} disabled={!results}>
            <Download size={15} /> Export CSV
          </button>
          <button type="button" className="btn btn-navy btn-sm" onClick={() => handleExport('pdf')} disabled={!results}>
            <Download size={15} /> Export PDF
          </button>
        </div>
      </div>

      {loading && <div className="card">Loading poll results...</div>}

      {results && !loading && (
        <>
          <div className="grid-stats">
            <div className="card">
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', fontWeight: 600 }}>Poll Status</div>
              <div style={{ marginTop: 8 }}><StatusBadge status={results.status} /></div>
            </div>
            <div className="card">
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', fontWeight: 600 }}>Voter Turnout</div>
              <div style={{ fontSize: '1.55rem', fontWeight: 800, color: 'var(--navy)' }}>
                {results.totalTurnout} / {results.totalEligibleVoters} ({results.turnoutPercentage}%)
              </div>
            </div>
            <div className="card">
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', fontWeight: 600 }}>Total Votes Cast</div>
              <div style={{ fontSize: '1.55rem', fontWeight: 800, color: 'var(--primary)' }}>{results.totalVotesCounted}</div>
            </div>
            <div className="card">
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', fontWeight: 600 }}>Leading / Winner(s)</div>
              <div style={{ fontWeight: 700, color: 'var(--success)', marginTop: 6, display: 'flex', alignItems: 'center', gap: 6 }}>
                <Trophy size={16} />
                <span>
                  {results.winners.length === 0
                    ? 'No votes yet'
                    : results.hasTieForFirst
                    ? `TIE: ${results.winners.map((w) => w.fullName).join(', ')}`
                    : results.winners[0].fullName}
                </span>
              </div>
            </div>
          </div>

          <div className="card">
            <h3 style={{ marginTop: 0 }}>Vote Distribution</h3>
            {results.rankings.length === 0 ? (
              <p style={{ color: 'var(--text-muted)' }}>No contestants assigned to this poll.</p>
            ) : (
              <div style={{ width: '100%', height: 300 }}>
                <ResponsiveContainer>
                  <BarChart data={results.rankings}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                    <XAxis dataKey="fullName" />
                    <YAxis allowDecimals={false} />
                    <Tooltip />
                    <Bar dataKey="voteCount" name="Votes" fill="#4318ff" radius={[8, 8, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            )}
          </div>

          <div className="card">
            <h3 style={{ marginTop: 0 }}>Contestant Standings</h3>
            <div className="table-wrapper">
              <table>
                <thead>
                  <tr>
                    <th>Rank</th>
                    <th>Contestant</th>
                    <th>Department</th>
                    <th>Year</th>
                    <th>Votes</th>
                    <th>Share %</th>
                    <th>Tie</th>
                  </tr>
                </thead>
                <tbody>
                  {results.rankings.map((r) => (
                    <tr key={r.contestantId}>
                      <td style={{ fontWeight: 800 }}>#{r.rank}</td>
                      <td style={{ fontWeight: 600 }}>{r.fullName}</td>
                      <td>{r.department}</td>
                      <td>Year {r.studyYear}</td>
                      <td style={{ fontWeight: 700 }}>{r.voteCount}</td>
                      <td>{r.votePercentage}%</td>
                      <td>{r.tie ? <span className="badge badge-closed">TIE</span> : '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          {participation && (
            <div className="card">
              <h3 style={{ marginTop: 0 }}>Voter Participation Roll</h3>
              {participation.participants.length === 0 ? (
                <p style={{ color: 'var(--text-muted)' }}>No voters have participated in this poll yet.</p>
              ) : (
                <div className="table-wrapper">
                  <table>
                    <thead>
                      <tr>
                        <th>Voter Name</th>
                        <th>Enrollment Number</th>
                        <th>Status</th>
                        <th>Submitted At</th>
                      </tr>
                    </thead>
                    <tbody>
                      {participation.participants.map((p) => (
                        <tr key={p.voterId}>
                          <td style={{ fontWeight: 600 }}>{p.fullName}</td>
                          <td><code>{p.enrollmentNumber}</code></td>
                          <td><span className="badge badge-open">{p.participationStatus}</span></td>
                          <td>{new Date(p.submittedAt).toLocaleString()}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}
        </>
      )}
    </div>
  );
}
