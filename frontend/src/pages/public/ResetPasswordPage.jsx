import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { authApi } from '../../api/endpoints';
import { ensureCsrfToken, getErrorMessage } from '../../api/httpClient';
import { useToast } from '../../context/ToastContext';

export default function ResetPasswordPage() {
  const navigate = useNavigate();
  const { addToast } = useToast();
  const [token, setToken] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await ensureCsrfToken();
      const res = await authApi.resetPassword({ token, newPassword });
      addToast(res.message, 'success');
      navigate('/login');
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div style={{ maxWidth: 440, margin: '52px auto', padding: '0 16px' }}>
      <div className="card">
        <h2 style={{ marginTop: 0, color: 'var(--navy)' }}>Complete Password Reset</h2>
        {error && <div className="alert alert-danger">{error}</div>}
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label htmlFor="resetToken">Reset Token</label>
            <input
              id="resetToken"
              className="form-control"
              required
              value={token}
              onChange={(e) => setToken(e.target.value)}
            />
          </div>
          <div className="form-group">
            <label htmlFor="newPassword">New Password</label>
            <input
              id="newPassword"
              type="password"
              className="form-control"
              required
              minLength={8}
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              placeholder="Min 8 chars, upper, lower, number & symbol"
            />
          </div>
          <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={submitting}>
            {submitting ? 'Updating...' : 'Reset Password'}
          </button>
        </form>
        <p style={{ textAlign: 'center', marginTop: 16, fontSize: '0.86rem' }}>
          <Link to="/login">Return to Sign In</Link>
        </p>
      </div>
    </div>
  );
}
