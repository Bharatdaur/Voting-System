import React from 'react';

export function StatusBadge({ status }) {
  const map = {
    OPEN: 'badge-open',
    SCHEDULED: 'badge-scheduled',
    DRAFT: 'badge-draft',
    CLOSED: 'badge-closed',
    ARCHIVED: 'badge-archived',
    ACTIVE: 'badge-open',
    INACTIVE: 'badge-danger',
  };
  const cls = map[status] || 'badge-draft';
  return <span className={`badge ${cls}`}>{status}</span>;
}

export function ConfirmModal({ open, title, message, confirmLabel = 'Confirm', danger = false, onCancel, onConfirm, busy = false }) {
  if (!open) return null;
  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true">
      <div className="modal-card">
        <h3 style={{ marginTop: 0, marginBottom: 8 }}>{title}</h3>
        <p style={{ color: 'var(--text-muted)', marginTop: 0, marginBottom: 20 }}>{message}</p>
        <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
          <button type="button" className="btn btn-outline" onClick={onCancel} disabled={busy}>
            Cancel
          </button>
          <button
            type="button"
            className={`btn ${danger ? 'btn-danger' : 'btn-primary'}`}
            onClick={onConfirm}
            disabled={busy}
          >
            {busy ? 'Processing...' : confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
}
