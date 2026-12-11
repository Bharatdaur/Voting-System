import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { authApi, voterApi } from '../../api/endpoints';
import { getErrorMessage } from '../../api/httpClient';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';

export default function VoterSettingsPage() {
  const { user, refreshProfile, logout } = useAuth();
  const { addToast } = useToast();
  const navigate = useNavigate();

  const [fullName, setFullName] = useState(user?.fullName || '');
  const [pwdForm, setPwdForm] = useState({ currentPassword: '', newPassword: '' });

  const handleProfileSave = async (e) => {
    e.preventDefault();
    try {
      await voterApi.updateProfile({ fullName });
      await refreshProfile();
      addToast('Profile updated.', 'success');
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  };

  const handlePasswordChange = async (e) => {
    e.preventDefault();
    try {
      const res = await authApi.changePassword(pwdForm);
      addToast(res.message, 'success');
      await logout();
      navigate('/login');
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  };

  return (
    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: 22 }}>
      <div className="card">
        <h3 style={{ marginTop: 0 }}>Voter Profile</h3>
        <form onSubmit={handleProfileSave}>
          <div className="form-group">
            <label>Enrollment Number (Read-Only)</label>
            <input className="form-control" disabled value={user?.enrollmentNumber || ''} />
          </div>
          <div className="form-group">
            <label>Email (Read-Only)</label>
            <input className="form-control" disabled value={user?.email || ''} />
          </div>
          <div className="form-group">
            <label>Full Name</label>
            <input
              className="form-control"
              required
              minLength={2}
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
            />
          </div>
          <button type="submit" className="btn btn-primary">Save Profile</button>
        </form>
      </div>

      <div className="card">
        <h3 style={{ marginTop: 0 }}>Change Password</h3>
        <form onSubmit={handlePasswordChange}>
          <div className="form-group">
            <label>Current Password</label>
            <input
              type="password"
              className="form-control"
              required
              value={pwdForm.currentPassword}
              onChange={(e) => setPwdForm({ ...pwdForm, currentPassword: e.target.value })}
            />
          </div>
          <div className="form-group">
            <label>New Password</label>
            <input
              type="password"
              className="form-control"
              required
              minLength={8}
              value={pwdForm.newPassword}
              onChange={(e) => setPwdForm({ ...pwdForm, newPassword: e.target.value })}
            />
          </div>
          <button type="submit" className="btn btn-navy">Update Password</button>
        </form>
      </div>
    </div>
  );
}
