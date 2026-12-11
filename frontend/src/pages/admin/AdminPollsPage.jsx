import React, { useCallback, useEffect, useState } from 'react';
import { adminApi } from '../../api/endpoints';
import { getErrorMessage } from '../../api/httpClient';
import { StatusBadge } from '../../components/CommonUi';
import { useToast } from '../../context/ToastContext';

function toLocalDateTimeInput(iso) {
  if (!iso) return '';
  const d = new Date(iso);
  const offset = d.getTimezoneOffset();
  const local = new Date(d.getTime() - offset * 60000);
  return local.toISOString().slice(0, 16);
}

export default function AdminPollsPage() {
  const { addToast } = useToast();
  const [polls, setPolls] = useState([]);
  const [contestants, setContestants] = useState([]);
  const [selectedPollDetail, setSelectedPollDetail] = useState(null);
  const [selectedContestantIds, setSelectedContestantIds] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);

  const [editingId, setEditingId] = useState(null);
  const [form, setForm] = useState({
    title: '',
    description: '',
    category: 'Selection Competition',
    startTime: '',
    endTime: '',
  });

  const loadAll = useCallback(async () => {
    setLoading(true);
    try {
      const [pollList, contestantList] = await Promise.all([
        adminApi.listPolls(statusFilter || undefined),
        adminApi.listContestants(),
      ]);
      setPolls(pollList);
      setContestants(contestantList);
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, addToast]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const resetForm = () => {
    setEditingId(null);
    setForm({
      title: '',
      description: '',
      category: 'Selection Competition',
      startTime: '',
      endTime: '',
    });
  };

  const handleSavePoll = async (e) => {
    e.preventDefault();
    try {
      const payload = {
        title: form.title,
        description: form.description,
        category: form.category,
        startTime: new Date(form.startTime).toISOString(),
        endTime: new Date(form.endTime).toISOString(),
      };
      if (editingId) {
        await adminApi.updatePoll(editingId, payload);
        addToast('Poll updated successfully.', 'success');
      } else {
        await adminApi.createPoll(payload);
        addToast('Poll created in DRAFT status.', 'success');
      }
      resetForm();
      loadAll();
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  };

  const handleTransition = async (pollId, action) => {
    try {
      if (action === 'schedule') await adminApi.schedulePoll(pollId);
      if (action === 'open') await adminApi.openPoll(pollId);
      if (action === 'close') await adminApi.closePoll(pollId);
      if (action === 'archive') await adminApi.archivePoll(pollId);
      addToast(`Poll ${action}d successfully.`, 'success');
      loadAll();
      if (selectedPollDetail?.poll?.id === pollId) {
        const detail = await adminApi.getPollDetail(pollId);
        setSelectedPollDetail(detail);
      }
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  };

  const openAssignmentPanel = async (pollId) => {
    try {
      const detail = await adminApi.getPollDetail(pollId);
      setSelectedPollDetail(detail);
      setSelectedContestantIds([]);
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  };

  const handleAssignContestants = async () => {
    if (!selectedPollDetail || selectedContestantIds.length === 0) return;
    try {
      await adminApi.assignContestants(selectedPollDetail.poll.id, selectedContestantIds);
      addToast('Contestants assigned to poll.', 'success');
      setSelectedContestantIds([]);
      const detail = await adminApi.getPollDetail(selectedPollDetail.poll.id);
      setSelectedPollDetail(detail);
      loadAll();
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  };

  const handleRemoveContestant = async (contestantId) => {
    if (!selectedPollDetail) return;
    try {
      await adminApi.removeContestantFromPoll(selectedPollDetail.poll.id, contestantId);
      addToast('Contestant removed from poll.', 'success');
      const detail = await adminApi.getPollDetail(selectedPollDetail.poll.id);
      setSelectedPollDetail(detail);
      loadAll();
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  };

  return (
    <div style={{ display: 'grid', gap: 22 }}>
      <div className="card">
        <h3 style={{ marginTop: 0 }}>{editingId ? 'Edit Poll' : 'Create New Voting Poll'}</h3>
        <form onSubmit={handleSavePoll} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: 14 }}>
          <div className="form-group">
            <label>Poll Title</label>
            <input
              className="form-control"
              required
              value={form.title}
              onChange={(e) => setForm({ ...form, title: e.target.value })}
              placeholder="e.g., Ms. Fresher 2026"
            />
          </div>
          <div className="form-group">
            <label>Category</label>
            <input
              className="form-control"
              required
              value={form.category}
              onChange={(e) => setForm({ ...form, category: e.target.value })}
            />
          </div>
          <div className="form-group">
            <label>Start Date & Time</label>
            <input
              type="datetime-local"
              className="form-control"
              required
              value={form.startTime}
              onChange={(e) => setForm({ ...form, startTime: e.target.value })}
            />
          </div>
          <div className="form-group">
            <label>End Date & Time</label>
            <input
              type="datetime-local"
              className="form-control"
              required
              value={form.endTime}
              onChange={(e) => setForm({ ...form, endTime: e.target.value })}
            />
          </div>
          <div className="form-group" style={{ gridColumn: '1 / -1' }}>
            <label>Description</label>
            <textarea
              className="form-control"
              rows={2}
              value={form.description}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
            />
          </div>
          <div style={{ gridColumn: '1 / -1', display: 'flex', gap: 10 }}>
            <button type="submit" className="btn btn-primary">
              {editingId ? 'Save Changes' : 'Create Poll'}
            </button>
            {editingId && (
              <button type="button" className="btn btn-outline" onClick={resetForm}>
                Cancel Edit
              </button>
            )}
          </div>
        </form>
      </div>

      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14, flexWrap: 'wrap', gap: 10 }}>
          <h3 style={{ margin: 0 }}>All Polls</h3>
          <select
            className="form-control"
            style={{ width: 200 }}
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
          >
            <option value="">All Statuses</option>
            <option value="DRAFT">DRAFT</option>
            <option value="SCHEDULED">SCHEDULED</option>
            <option value="OPEN">OPEN</option>
            <option value="CLOSED">CLOSED</option>
            <option value="ARCHIVED">ARCHIVED</option>
          </select>
        </div>

        {loading ? (
          <p>Loading polls...</p>
        ) : polls.length === 0 ? (
          <p style={{ color: 'var(--text-muted)' }}>No polls found.</p>
        ) : (
          <div className="table-wrapper">
            <table>
              <thead>
                <tr>
                  <th>Title</th>
                  <th>Category</th>
                  <th>Window</th>
                  <th>Status</th>
                  <th>Contestants</th>
                  <th>Turnout</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {polls.map((p) => (
                  <tr key={p.id}>
                    <td style={{ fontWeight: 600 }}>{p.title}</td>
                    <td>{p.category}</td>
                    <td style={{ fontSize: '0.8rem' }}>
                      {new Date(p.startTime).toLocaleString()} →<br />
                      {new Date(p.endTime).toLocaleString()}
                    </td>
                    <td><StatusBadge status={p.status} /></td>
                    <td>{p.contestantCount}</td>
                    <td>{p.participationCount}</td>
                    <td>
                      <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                        <button type="button" className="btn btn-outline btn-sm" onClick={() => openAssignmentPanel(p.id)}>
                          Contestants
                        </button>
                        {(p.status === 'DRAFT' || p.status === 'SCHEDULED') && (
                          <button
                            type="button"
                            className="btn btn-outline btn-sm"
                            onClick={() => {
                              setEditingId(p.id);
                              setForm({
                                title: p.title,
                                description: p.description || '',
                                category: p.category,
                                startTime: toLocalDateTimeInput(p.startTime),
                                endTime: toLocalDateTimeInput(p.endTime),
                              });
                            }}
                          >
                            Edit
                          </button>
                        )}
                        {p.status === 'DRAFT' && (
                          <button type="button" className="btn btn-outline btn-sm" onClick={() => handleTransition(p.id, 'schedule')}>
                            Schedule
                          </button>
                        )}
                        {(p.status === 'DRAFT' || p.status === 'SCHEDULED') && (
                          <button type="button" className="btn btn-success btn-sm" onClick={() => handleTransition(p.id, 'open')}>
                            Open
                          </button>
                        )}
                        {p.status === 'OPEN' && (
                          <button type="button" className="btn btn-danger btn-sm" onClick={() => handleTransition(p.id, 'close')}>
                            Close
                          </button>
                        )}
                        {p.status === 'CLOSED' && (
                          <button type="button" className="btn btn-navy btn-sm" onClick={() => handleTransition(p.id, 'archive')}>
                            Archive
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {selectedPollDetail && (
        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
            <h3 style={{ margin: 0 }}>
              Assigned Contestants — {selectedPollDetail.poll.title}
            </h3>
            <button type="button" className="btn btn-outline btn-sm" onClick={() => setSelectedPollDetail(null)}>
              Close Panel
            </button>
          </div>

          <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', marginBottom: 16 }}>
            <select
              multiple
              className="form-control"
              style={{ minHeight: 110, maxWidth: 420 }}
              value={selectedContestantIds}
              onChange={(e) => setSelectedContestantIds(Array.from(e.target.selectedOptions, (o) => o.value))}
            >
              {contestants.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.fullName} ({c.department}, Year {c.studyYear})
                </option>
              ))}
            </select>
            <div>
              <button
                type="button"
                className="btn btn-primary"
                onClick={handleAssignContestants}
                disabled={selectedContestantIds.length === 0}
              >
                Assign Selected Contestants
              </button>
              <p style={{ fontSize: '0.8rem', color: 'var(--text-muted)', marginTop: 6 }}>
                Hold Ctrl/Cmd to select multiple contestants. At least 2 are required before opening a poll.
              </p>
            </div>
          </div>

          {selectedPollDetail.contestants.length === 0 ? (
            <p style={{ color: 'var(--text-muted)' }}>No contestants assigned to this poll yet.</p>
          ) : (
            <div className="table-wrapper">
              <table>
                <thead>
                  <tr>
                    <th>Name</th>
                    <th>Department</th>
                    <th>Study Year</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {selectedPollDetail.contestants.map((c) => (
                    <tr key={c.id}>
                      <td>{c.fullName}</td>
                      <td>{c.department}</td>
                      <td>Year {c.studyYear}</td>
                      <td>
                        <button
                          type="button"
                          className="btn btn-danger btn-sm"
                          onClick={() => handleRemoveContestant(c.id)}
                          disabled={selectedPollDetail.poll.status !== 'DRAFT' && selectedPollDetail.poll.status !== 'SCHEDULED'}
                        >
                          Remove
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
