import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { authApi } from '../../api/endpoints';
import { ensureCsrfToken, getErrorMessage } from '../../api/httpClient';

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setMessage('');
    setSubmitting(true);
    try {
      await ensureCsrfToken();
      const res = await authApi.forgotPassword({ email });
      setMessage(res.message);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div style={{ maxWidth: 440, margin: '52px auto', padding: '0 16px' }}>
      <div className="card">
        <h2 style={{ marginTop: 0, color: 'var(--navy)' }}>Password Recovery</h2>
        <p style={{ color: 'var(--text-muted)', fontSize: '0.9rem' }}>
          Enter your registered email address to initiate a single-use expiring password reset.
        </p>

        {message && <div className="alert alert-success">{message}</div>}
        {error && <div className="alert alert-danger">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label htmlFor="recoveryEmail">Email Address</label>
            <input
              id="recoveryEmail"
              type="email"
              className="form-control"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
          </div>
          <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={submitting}>
            {submitting ? 'Submitting...' : 'Request Reset'}
          </button>
        </form>

        <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: 18, fontSize: '0.86rem' }}>
          <Link to="/reset-password">Already have a reset token?</Link>
          <Link to="/login">Back to Login</Link>
        </div>
      </div>
    </div>
  );
}
