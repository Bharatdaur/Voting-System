import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { authApi } from '../../api/endpoints';
import { getErrorMessage } from '../../api/httpClient';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';

export default function AdminSettingsPage() {
  const { user, refreshProfile, logout } = useAuth();
  const { addToast } = useToast();
  const navigate = useNavigate();

  const [pwdForm, setPwdForm] = useState({ currentPassword: '', newPassword: '' });
  const [mfaSetup, setMfaSetup] = useState(null);
  const [verifyCode, setVerifyCode] = useState('');
  const [disableForm, setDisableForm] = useState({ password: '', totpCode: '' });

  const handleChangePassword = async (e) => {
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

  const handleInitMfa = async () => {
    try {
      const setup = await authApi.setupMfa();
      setMfaSetup(setup);
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  };

  const handleEnableMfa = async (e) => {
    e.preventDefault();
    try {
      const res = await authApi.verifyEnableMfa({ totpCode: verifyCode });
      addToast(res.message, 'success');
      setMfaSetup(null);
      setVerifyCode('');
      await refreshProfile();
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  };

  const handleDisableMfa = async (e) => {
    e.preventDefault();
    try {
      const res = await authApi.disableMfa(disableForm);
      addToast(res.message, 'success');
      setDisableForm({ password: '', totpCode: '' });
      await refreshProfile();
    } catch (err) {
      addToast(getErrorMessage(err), 'error');
    }
  };

  return (
    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: 22 }}>
      <div className="card">
        <h3 style={{ marginTop: 0 }}>Change Password</h3>
        <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem' }}>
          Update your administrator password. You will be asked to sign in again afterward.
        </p>
        <form onSubmit={handleChangePassword}>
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
          <button type="submit" className="btn btn-primary">Update Password</button>
        </form>
      </div>

      <div className="card">
        <h3 style={{ marginTop: 0 }}>Two-Factor Authentication</h3>
        <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem' }}>
          Status: <strong>{user?.mfaEnabled ? 'Enabled' : 'Disabled'}</strong>
        </p>

        {!user?.mfaEnabled && !mfaSetup && (
          <button type="button" className="btn btn-navy" onClick={handleInitMfa}>
            Set Up Authenticator App
          </button>
        )}

        {!user?.mfaEnabled && mfaSetup && (
          <div>
            <div className="alert alert-info">
              Add this setup key to your authenticator app: <br />
              <code style={{ wordBreak: 'break-all' }}>{mfaSetup.secret}</code>
            </div>
            <form onSubmit={handleEnableMfa}>
              <div className="form-group">
                <label>Enter 6-digit verification code</label>
                <input
                  className="form-control"
                  required
                  pattern="\d{6}"
                  maxLength={6}
                  value={verifyCode}
                  onChange={(e) => setVerifyCode(e.target.value)}
                />
              </div>
              <button type="submit" className="btn btn-success">Verify & Enable</button>
            </form>
          </div>
        )}

        {user?.mfaEnabled && (
          <form onSubmit={handleDisableMfa}>
            <div className="form-group">
              <label>Confirm Password</label>
              <input
                type="password"
                className="form-control"
                required
                value={disableForm.password}
                onChange={(e) => setDisableForm({ ...disableForm, password: e.target.value })}
              />
            </div>
            <div className="form-group">
              <label>Current 6-digit Code</label>
              <input
                className="form-control"
                required
                pattern="\d{6}"
                maxLength={6}
                value={disableForm.totpCode}
                onChange={(e) => setDisableForm({ ...disableForm, totpCode: e.target.value })}
              />
            </div>
            <button type="submit" className="btn btn-danger">Disable Two-Factor</button>
          </form>
        )}
      </div>
    </div>
  );
}
