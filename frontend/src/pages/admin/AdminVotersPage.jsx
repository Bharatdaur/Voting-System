import React, { useCallback, useEffect, useState } from 'react';
import { adminApi } from '../../api/endpoints';
import { getErrorMessage } from '../../api/httpClient';
import { ConfirmModal, StatusBadge } from '../../components/CommonUi';
import { useToast } from '../../context/ToastContext';

export default function AdminVotersPage() {
  const { addToast } = useToast();
  const [voters, setVoters] = useState([]);
  const [search, setSearch] = useState('');
  const [activeFilter, setActiveFilter] = useState('');
  const [targetVoter, setTargetVoter] = useState(null);

  const loadVoters = useCallback(async () => {
    try {
      const params = {};
      if (search) params.search = search;
      if (activeFilter !== '') params.active = activeFilter === 'true';
      const data = await adminApi.listVoters(params);
      setVoters(data);
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  }, [search, activeFilter, addToast]);

  useEffect(() => {
    loadVoters();
  }, [loadVoters]);

  const confirmToggle = async () => {
    if (!targetVoter) return;
    try {
      await adminApi.updateVoterStatus(targetVoter.id, !targetVoter.active);
      addToast(`Voter ${!targetVoter.active ? 'activated' : 'deactivated'}.`, 'success');
      setTargetVoter(null);
      loadVoters();
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
      setTargetVoter(null);
    }
  };

  return (
    <div className="card">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16, flexWrap: 'wrap', gap: 10 }}>
        <h3 style={{ margin: 0 }}>Registered Voters</h3>
        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
          <input
            className="form-control"
            style={{ width: 240 }}
            placeholder="Search name, email, enrollment..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <select
            className="form-control"
            style={{ width: 160 }}
            value={activeFilter}
            onChange={(e) => setActiveFilter(e.target.value)}
          >
            <option value="">All Status</option>
            <option value="true">Active Only</option>
            <option value="false">Inactive Only</option>
          </select>
        </div>
      </div>

      {voters.length === 0 ? (
        <p style={{ color: 'var(--text-muted)' }}>No voters match your search.</p>
      ) : (
        <div className="table-wrapper">
          <table>
            <thead>
              <tr>
                <th>Full Name</th>
                <th>Enrollment No.</th>
                <th>Email</th>
                <th>Polls Participated</th>
                <th>Status</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {voters.map((v) => (
                <tr key={v.id}>
                  <td style={{ fontWeight: 600 }}>{v.fullName}</td>
                  <td><code>{v.enrollmentNumber}</code></td>
                  <td>{v.email}</td>
                  <td>{v.pollsParticipatedCount}</td>
                  <td><StatusBadge status={v.active ? 'ACTIVE' : 'INACTIVE'} /></td>
                  <td>
                    <button
                      type="button"
                      className={`btn btn-sm ${v.active ? 'btn-danger' : 'btn-success'}`}
                      onClick={() => setTargetVoter(v)}
                    >
                      {v.active ? 'Deactivate' : 'Activate'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <ConfirmModal
        open={Boolean(targetVoter)}
        title={targetVoter?.active ? 'Deactivate Voter Account' : 'Activate Voter Account'}
        message={
          targetVoter?.active
            ? `Deactivating ${targetVoter?.fullName} immediately revokes their active sessions and blocks future voting.`
            : `Activate ${targetVoter?.fullName} to allow login and voting?`
        }
        confirmLabel={targetVoter?.active ? 'Deactivate' : 'Activate'}
        danger={Boolean(targetVoter?.active)}
        onCancel={() => setTargetVoter(null)}
        onConfirm={confirmToggle}
      />
    </div>
  );
}
