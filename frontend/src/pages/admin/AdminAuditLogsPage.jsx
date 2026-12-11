import React, { useCallback, useEffect, useState } from 'react';
import { adminApi } from '../../api/endpoints';
import { getErrorMessage } from '../../api/httpClient';
import { useToast } from '../../context/ToastContext';

export default function AdminAuditLogsPage() {
  const { addToast } = useToast();
  const [pageData, setPageData] = useState(null);
  const [actionFilter, setActionFilter] = useState('');
  const [page, setPage] = useState(0);

  const loadLogs = useCallback(async () => {
    try {
      const data = await adminApi.getAuditLogs({
        action: actionFilter || undefined,
        page,
        size: 15,
      });
      setPageData(data);
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  }, [actionFilter, page, addToast]);

  useEffect(() => {
    loadLogs();
  }, [loadLogs]);

  return (
    <div className="card">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16, flexWrap: 'wrap', gap: 10 }}>
        <h3 style={{ margin: 0 }}>Activity Logs</h3>
        <input
          className="form-control"
          style={{ width: 260 }}
          placeholder="Filter exact action (e.g. POLL_OPENED)"
          value={actionFilter}
          onChange={(e) => {
            setPage(0);
            setActionFilter(e.target.value);
          }}
        />
      </div>

      {!pageData ? (
        <p>Loading audit logs...</p>
      ) : pageData.content.length === 0 ? (
        <p style={{ color: 'var(--text-muted)' }}>No audit entries found.</p>
      ) : (
        <>
          <div className="table-wrapper">
            <table>
              <thead>
                <tr>
                  <th>Timestamp</th>
                  <th>Action</th>
                  <th>Actor Role</th>
                  <th>Target</th>
                  <th>IP Address</th>
                  <th>Details</th>
                </tr>
              </thead>
              <tbody>
                {pageData.content.map((log) => (
                  <tr key={log.id}>
                    <td style={{ fontSize: '0.82rem' }}>{new Date(log.createdAt).toLocaleString()}</td>
                    <td><code>{log.action}</code></td>
                    <td>{log.actorRole || 'SYSTEM/ANON'}</td>
                    <td style={{ fontSize: '0.82rem' }}>
                      {log.targetType ? `${log.targetType}: ${log.targetId || ''}` : '—'}
                    </td>
                    <td style={{ fontSize: '0.82rem' }}>{log.ipAddress || '—'}</td>
                    <td style={{ fontSize: '0.86rem', color: 'var(--text-muted)' }}>{log.details}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: 14 }}>
            <span style={{ fontSize: '0.86rem', color: 'var(--text-muted)' }}>
              Page {pageData.number + 1} of {Math.max(pageData.totalPages, 1)} ({pageData.totalElements} entries)
            </span>
            <div style={{ display: 'flex', gap: 8 }}>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                disabled={pageData.first}
                onClick={() => setPage((p) => p - 1)}
              >
                Previous
              </button>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                disabled={pageData.last}
                onClick={() => setPage((p) => p + 1)}
              >
                Next
              </button>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
