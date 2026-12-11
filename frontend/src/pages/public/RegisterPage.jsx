import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { authApi } from '../../api/endpoints';
import { ensureCsrfToken, getErrorMessage } from '../../api/httpClient';
import { useToast } from '../../context/ToastContext';

export default function RegisterPage() {
  const navigate = useNavigate();
  const { addToast } = useToast();
  const [form, setForm] = useState({
    fullName: '',
    email: '',
    enrollmentNumber: '',
    password: '',
    confirmPassword: '',
  });
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (form.password !== form.confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setSubmitting(true);
    try {
      await ensureCsrfToken();
      await authApi.register({
        fullName: form.fullName,
        email: form.email,
        enrollmentNumber: form.enrollmentNumber,
        password: form.password,
      });
      addToast('Registration successful! Please sign in to vote.', 'success');
      navigate('/login');
    } catch (err) {
      setError(getErrorMessage(err, 'Registration failed.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div style={{ maxWidth: 480, margin: '44px auto', padding: '0 16px' }}>
      <div className="card">
        <h2 style={{ marginTop: 0, color: 'var(--navy)' }}>Voter Registration</h2>
        <p style={{ color: 'var(--text-muted)', fontSize: '0.9rem', marginBottom: 20 }}>
          Create your verified student voter account. Each enrollment number and email can register once.
        </p>

        {error && <div className="alert alert-danger">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label htmlFor="fullName">Full Name</label>
            <input
              id="fullName"
              className="form-control"
              required
              minLength={2}
              maxLength={120}
              value={form.fullName}
              onChange={(e) => setForm({ ...form, fullName: e.target.value })}
              placeholder="e.g., Karan Mehta"
            />
          </div>

          <div className="form-group">
            <label htmlFor="enrollmentNumber">Enrollment Number</label>
            <input
              id="enrollmentNumber"
              className="form-control"
              required
              pattern="[A-Za-z0-9\-_/]{4,40}"
              value={form.enrollmentNumber}
              onChange={(e) => setForm({ ...form, enrollmentNumber: e.target.value })}
              placeholder="e.g., 0827CS241051"
            />
          </div>

          <div className="form-group">
            <label htmlFor="email">College Email Address</label>
            <input
              id="email"
              type="email"
              className="form-control"
              required
              value={form.email}
              onChange={(e) => setForm({ ...form, email: e.target.value })}
              placeholder="student@acropolis.edu.in"
            />
          </div>

          <div className="form-group">
            <label htmlFor="password">Password</label>
            <input
              id="password"
              type="password"
              className="form-control"
              required
              minLength={8}
              value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })}
              placeholder="Min 8 chars, upper, lower, number & symbol"
            />
          </div>

          <div className="form-group">
            <label htmlFor="confirmPassword">Confirm Password</label>
            <input
              id="confirmPassword"
              type="password"
              className="form-control"
              required
              value={form.confirmPassword}
              onChange={(e) => setForm({ ...form, confirmPassword: e.target.value })}
            />
          </div>

          <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={submitting}>
            {submitting ? 'Creating Account...' : 'Create Voter Account'}
          </button>
        </form>

        <p style={{ textAlign: 'center', fontSize: '0.88rem', color: 'var(--text-muted)', marginTop: 18, marginBottom: 0 }}>
          Already registered? <Link to="/login">Sign in here</Link>
        </p>
      </div>
    </div>
  );
}
