import React, { useCallback, useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { CheckCircle2 } from 'lucide-react';
import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid } from 'recharts';
import { voterApi } from '../../api/endpoints';
import { getErrorMessage } from '../../api/httpClient';
import { ConfirmModal, StatusBadge } from '../../components/CommonUi';
import { useToast } from '../../context/ToastContext';

export default function VoterPollDetailPage() {
  const { id } = useParams();
  const { addToast } = useToast();

  const [detail, setDetail] = useState(null);
  const [results, setResults] = useState(null);
  const [selectedContestant, setSelectedContestant] = useState(null);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [confirmation, setConfirmation] = useState(null);
  const [error, setError] = useState('');

  const loadDetail = useCallback(async () => {
    try {
      const d = await voterApi.getPollDetail(id);
      setDetail(d);
      if (d.poll.status === 'CLOSED' || d.poll.status === 'ARCHIVED') {
        const res = await voterApi.getClosedPollResults(id);
        setResults(res);
      }
    } catch (err) {
      setError(getErrorMessage(err));
    }
  }, [id]);

  useEffect(() => {
    loadDetail();
  }, [loadDetail]);

  const submitVote = async () => {
    if (!selectedContestant) return;
    setSubmitting(true);
    try {
      const receipt = await voterApi.castVote(id, selectedContestant.id);
      setConfirmation(receipt);
      setConfirmOpen(false);
      addToast('Your anonymous vote was recorded!', 'success');
      await loadDetail();
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
      setConfirmOpen(false);
      await loadDetail();
    } finally {
      setSubmitting(false);
    }
  };

  if (error) return <div className="alert alert-danger">{error}</div>;
  if (!detail) return <div className="card">Loading poll details...</div>;

  const { poll, contestants } = detail;
  const canVote = poll.votingCurrentlyOpen && !poll.hasVoted;

  return (
    <div style={{ display: 'grid', gap: 22 }}>
      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
          <h2 style={{ margin: 0, color: 'var(--navy)' }}>{poll.title}</h2>
          <StatusBadge status={poll.status} />
        </div>
        <p style={{ color: 'var(--text-muted)', margin: '8px 0' }}>{poll.description || poll.category}</p>
        <div style={{ fontSize: '0.86rem', color: 'var(--text-muted)' }}>
          Voting Window: {new Date(poll.startTime).toLocaleString()} → {new Date(poll.endTime).toLocaleString()}
        </div>
      </div>

      {confirmation && (
        <div className="alert alert-success" style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
          <CheckCircle2 size={22} />
          <div>
            <strong>{confirmation.message}</strong>
            <div style={{ fontSize: '0.85rem' }}>
              Poll: {confirmation.pollTitle} • Status: {confirmation.participationStatus} • Recorded: {new Date(confirmation.submittedAt).toLocaleString()}
            </div>
          </div>
        </div>
      )}

      {poll.hasVoted && !confirmation && (
        <div className="alert alert-info">
          You have already cast your one permitted vote in this poll. Your ballot choice remains anonymous and cannot be altered.
        </div>
      )}

      {!poll.votingCurrentlyOpen && poll.status === 'OPEN' && (
        <div className="alert alert-warning">
          This poll is marked OPEN, but the current time is outside the scheduled voting window.
        </div>
      )}

      <div className="card">
        <h3 style={{ marginTop: 0 }}>Contestants ({contestants.length})</h3>
        {contestants.length === 0 ? (
          <p style={{ color: 'var(--text-muted)' }}>No contestants assigned yet.</p>
        ) : (
          <div className="grid-cards">
            {contestants.map((c) => {
              const isSelected = selectedContestant?.id === c.id;
              return (
                <div
                  key={c.id}
                  className="card"
                  style={{
                    boxShadow: 'none',
                    borderColor: isSelected ? 'var(--primary)' : 'var(--border)',
                    background: isSelected ? 'var(--primary-soft)' : '#fff',
                  }}
                >
                  <h4 style={{ margin: '0 0 4px' }}>{c.fullName}</h4>
                  <div style={{ fontSize: '0.84rem', color: 'var(--primary)', fontWeight: 600, marginBottom: 8 }}>
                    {c.department} • Year {c.studyYear}
                  </div>
                  <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem', margin: '0 0 14px' }}>
                    {c.description || 'Competition finalist'}
                  </p>
                  {canVote && (
                    <button
                      type="button"
                      className={`btn btn-sm ${isSelected ? 'btn-primary' : 'btn-outline'}`}
                      onClick={() => setSelectedContestant(c)}
                    >
                      {isSelected ? 'Selected' : 'Select Contestant'}
                    </button>
                  )}
                </div>
              );
            })}
          </div>
        )}

        {canVote && contestants.length > 0 && (
          <div style={{ marginTop: 20, display: 'flex', justifyContent: 'flex-end' }}>
            <button
              type="button"
              className="btn btn-success"
              disabled={!selectedContestant}
              onClick={() => setConfirmOpen(true)}
            >
              Submit Official Vote
            </button>
          </div>
        )}
      </div>

      {results && (
        <div className="card">
          <h3 style={{ marginTop: 0 }}>Published Official Results</h3>
          <div style={{ width: '100%', height: 260, marginBottom: 18 }}>
            <ResponsiveContainer>
              <BarChart data={results.rankings}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="fullName" />
                <YAxis allowDecimals={false} />
                <Tooltip />
                <Bar dataKey="voteCount" name="Votes" fill="#0f2c59" radius={[6, 6, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
          <div className="table-wrapper">
            <table>
              <thead>
                <tr>
                  <th>Rank</th>
                  <th>Contestant</th>
                  <th>Department</th>
                  <th>Votes</th>
                  <th>Share %</th>
                </tr>
              </thead>
              <tbody>
                {results.rankings.map((r) => (
                  <tr key={r.contestantId}>
                    <td style={{ fontWeight: 700 }}>#{r.rank} {r.tie ? '(Tie)' : ''}</td>
                    <td style={{ fontWeight: 600 }}>{r.fullName}</td>
                    <td>{r.department}</td>
                    <td>{r.voteCount}</td>
                    <td>{r.votePercentage}%</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <ConfirmModal
        open={confirmOpen}
        title="Confirm Your Vote"
        message={`You are about to cast your single anonymous vote for "${selectedContestant?.fullName}" in "${poll.title}". Once submitted, votes cannot be changed or deleted.`}
        confirmLabel="Cast Anonymous Vote"
        busy={submitting}
        onCancel={() => setConfirmOpen(false)}
        onConfirm={submitVote}
      />
    </div>
  );
}
