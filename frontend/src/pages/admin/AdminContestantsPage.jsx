import React, { useCallback, useEffect, useState } from 'react';
import { adminApi } from '../../api/endpoints';
import { getErrorMessage } from '../../api/httpClient';
import { ConfirmModal } from '../../components/CommonUi';
import { useToast } from '../../context/ToastContext';

export default function AdminContestantsPage() {
  const { addToast } = useToast();
  const [contestants, setContestants] = useState([]);
  const [search, setSearch] = useState('');
  const [editingId, setEditingId] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [form, setForm] = useState({
    fullName: '',
    department: 'CSE',
    studyYear: 2,
    description: '',
    photoUrl: '',
  });

  const loadContestants = useCallback(async () => {
    try {
      const list = await adminApi.listContestants(search || undefined);
      setContestants(list);
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  }, [search, addToast]);

  useEffect(() => {
    loadContestants();
  }, [loadContestants]);

  const resetForm = () => {
    setEditingId(null);
    setForm({ fullName: '', department: 'CSE', studyYear: 2, description: '', photoUrl: '' });
  };

  const handleSave = async (e) => {
    e.preventDefault();
    try {
      const payload = { ...form, studyYear: Number(form.studyYear) };
      if (editingId) {
        await adminApi.updateContestant(editingId, payload);
        addToast('Contestant updated.', 'success');
      } else {
        await adminApi.createContestant(payload);
        addToast('Contestant added.', 'success');
      }
      resetForm();
      loadContestants();
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  };

  const confirmDelete = async () => {
    if (!deleteTarget) return;
    try {
      await adminApi.deleteContestant(deleteTarget.id);
      addToast('Contestant deleted.', 'success');
      setDeleteTarget(null);
      loadContestants();
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
      setDeleteTarget(null);
    }
  };

  return (
    <div style={{ display: 'grid', gap: 22 }}>
      <div className="card">
        <h3 style={{ marginTop: 0 }}>{editingId ? 'Update Contestant' : 'Add Contestant'}</h3>
        <form onSubmit={handleSave} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(210px, 1fr))', gap: 14 }}>
          <div className="form-group">
            <label>Full Name</label>
            <input className="form-control" required value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} />
          </div>
          <div className="form-group">
            <label>Department</label>
            <input className="form-control" required value={form.department} onChange={(e) => setForm({ ...form, department: e.target.value })} />
          </div>
          <div className="form-group">
            <label>Study Year (1–6)</label>
            <input type="number" min={1} max={6} className="form-control" required value={form.studyYear} onChange={(e) => setForm({ ...form, studyYear: e.target.value })} />
          </div>
          <div className="form-group">
            <label>Photo URL (optional https://)</label>
            <input type="url" className="form-control" value={form.photoUrl} onChange={(e) => setForm({ ...form, photoUrl: e.target.value })} />
          </div>
          <div className="form-group" style={{ gridColumn: '1 / -1' }}>
            <label>Profile / Talent Bio</label>
            <textarea className="form-control" rows={2} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
          </div>
          <div style={{ gridColumn: '1 / -1', display: 'flex', gap: 10 }}>
            <button type="submit" className="btn btn-primary">{editingId ? 'Update Contestant' : 'Add Contestant'}</button>
            {editingId && <button type="button" className="btn btn-outline" onClick={resetForm}>Cancel</button>}
          </div>
        </form>
      </div>

      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14, flexWrap: 'wrap', gap: 10 }}>
          <h3 style={{ margin: 0 }}>Contestant Directory</h3>
          <input
            className="form-control"
            style={{ width: 250 }}
            placeholder="Search by name or department..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>

        {contestants.length === 0 ? (
          <p style={{ color: 'var(--text-muted)' }}>No contestants found.</p>
        ) : (
          <div className="table-wrapper">
            <table>
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Department</th>
                  <th>Study Year</th>
                  <th>Description</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {contestants.map((c) => (
                  <tr key={c.id}>
                    <td style={{ fontWeight: 600 }}>{c.fullName}</td>
                    <td>{c.department}</td>
                    <td>Year {c.studyYear}</td>
                    <td style={{ maxWidth: 340, color: 'var(--text-muted)' }}>{c.description || '—'}</td>
                    <td>
                      <div style={{ display: 'flex', gap: 8 }}>
                        <button
                          type="button"
                          className="btn btn-outline btn-sm"
                          onClick={() => {
                            setEditingId(c.id);
                            setForm({
                              fullName: c.fullName,
                              department: c.department,
                              studyYear: c.studyYear,
                              description: c.description || '',
                              photoUrl: c.photoUrl || '',
                            });
                          }}
                        >
                          Edit
                        </button>
                        <button type="button" className="btn btn-danger btn-sm" onClick={() => setDeleteTarget(c)}>
                          Delete
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <ConfirmModal
        open={Boolean(deleteTarget)}
        title="Delete Contestant"
        message={`Delete ${deleteTarget?.fullName}? Contestants assigned to polls or linked to ballots cannot be removed.`}
        confirmLabel="Delete"
        danger
        onCancel={() => setDeleteTarget(null)}
        onConfirm={confirmDelete}
      />
    </div>
  );
}
