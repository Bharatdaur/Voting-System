import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { LogIn } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { getErrorMessage } from '../../api/httpClient';
import { useToast } from '../../context/ToastContext';

export default function LoginPage() {
  const { login } = useAuth();
  const { addToast } = useToast();
  const navigate = useNavigate();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [totpCode, setTotpCode] = useState('');
  const [mfaPrompt, setMfaPrompt] = useState(false);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const profile = await login({
        email,
        password,
        totpCode: mfaPrompt && totpCode ? totpCode : undefined,
      });
      addToast(`Welcome back, ${profile.fullName}`, 'success');
      navigate(profile.role === 'ADMIN' ? '/admin' : '/voter', { replace: true });
    } catch (err) {
      const code = err?.response?.data?.errorCode;
      if (code === 'MFA_REQUIRED') {
        setMfaPrompt(true);
        setError('Please enter your 6-digit verification code.');
      } else {
        setError(getErrorMessage(err, 'Invalid email or password.'));
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div style={{ maxWidth: 440, margin: '56px auto', padding: '0 16px' }}>
      <div className="card" style={{ padding: 28 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 8 }}>
          <LogIn size={22} color="#4318ff" />
          <h2 style={{ margin: 0, color: 'var(--navy)' }}>Sign In</h2>
        </div>
        <p style={{ color: 'var(--text-muted)', fontSize: '0.9rem', marginBottom: 20 }}>
          Sign in with your registered email and password to access your voting portal.
        </p>

        {error && <div className="alert alert-danger">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label htmlFor="email">Email Address</label>
            <input
              id="email"
              type="email"
              className="form-control"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@acropolis.edu.in"
            />
          </div>

          <div className="form-group">
            <label htmlFor="password">Password</label>
            <input
              id="password"
              type="password"
              className="form-control"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          {mfaPrompt && (
            <div className="form-group">
              <label htmlFor="totpCode">Verification Code (6 digits)</label>
              <input
                id="totpCode"
                type="text"
                inputMode="numeric"
                pattern="\d{6}"
                maxLength={6}
                className="form-control"
                required
                value={totpCode}
                onChange={(e) => setTotpCode(e.target.value)}
                placeholder="123456"
              />
            </div>
          )}

          <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={submitting}>
            {submitting ? 'Signing In...' : 'Sign In'}
          </button>
        </form>

        <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: 18, fontSize: '0.86rem' }}>
          <Link to="/forgot-password">Forgot password?</Link>
          <Link to="/register">Register as Voter</Link>
        </div>
      </div>
    </div>
  );
}
