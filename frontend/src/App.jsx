import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import {
  LayoutDashboard,
  Vote,
  Users,
  Award,
  BarChart3,
  ScrollText,
  Settings,
  History,
} from 'lucide-react';
import { ToastProvider } from './context/ToastContext';
import { AuthProvider } from './context/AuthContext';
import { RequireRole } from './routes/ProtectedRoutes';
import { DashboardLayout, PublicLayout } from './layouts/Layouts';

import LandingPage from './pages/public/LandingPage';
import AboutPage from './pages/public/AboutPage';
import RegisterPage from './pages/public/RegisterPage';
import LoginPage from './pages/public/LoginPage';
import ForgotPasswordPage from './pages/public/ForgotPasswordPage';
import ResetPasswordPage from './pages/public/ResetPasswordPage';

import AdminDashboardPage from './pages/admin/AdminDashboardPage';
import AdminPollsPage from './pages/admin/AdminPollsPage';
import AdminContestantsPage from './pages/admin/AdminContestantsPage';
import AdminVotersPage from './pages/admin/AdminVotersPage';
import AdminResultsPage from './pages/admin/AdminResultsPage';
import AdminAuditLogsPage from './pages/admin/AdminAuditLogsPage';
import AdminSettingsPage from './pages/admin/AdminSettingsPage';

import VoterDashboardPage from './pages/voter/VoterDashboardPage';
import VoterPollsPage from './pages/voter/VoterPollsPage';
import VoterPollDetailPage from './pages/voter/VoterPollDetailPage';
import VoterHistoryPage from './pages/voter/VoterHistoryPage';
import VoterSettingsPage from './pages/voter/VoterSettingsPage';

const ADMIN_LINKS = [
  { to: '/admin', label: 'Overview', icon: LayoutDashboard, end: true },
  { to: '/admin/polls', label: 'Polls & Schedule', icon: Vote },
  { to: '/admin/contestants', label: 'Contestants', icon: Award },
  { to: '/admin/voters', label: 'Voters', icon: Users },
  { to: '/admin/results', label: 'Results & Reports', icon: BarChart3 },
  { to: '/admin/audit-logs', label: 'Activity Logs', icon: ScrollText },
  { to: '/admin/settings', label: 'Account Settings', icon: Settings },
];

const VOTER_LINKS = [
  { to: '/voter', label: 'Overview', icon: LayoutDashboard, end: true },
  { to: '/voter/polls', label: 'Polls & Voting', icon: Vote },
  { to: '/voter/history', label: 'Voting History', icon: History },
  { to: '/voter/settings', label: 'Profile Settings', icon: Settings },
];

export default function App() {
  return (
    <ToastProvider>
      <AuthProvider>
        <BrowserRouter>
          <Routes>
            <Route element={<PublicLayout />}>
              <Route path="/" element={<LandingPage />} />
              <Route path="/about" element={<AboutPage />} />
              <Route path="/register" element={<RegisterPage />} />
              <Route path="/login" element={<LoginPage />} />
              <Route path="/forgot-password" element={<ForgotPasswordPage />} />
              <Route path="/reset-password" element={<ResetPasswordPage />} />
            </Route>

            <Route
              path="/admin"
              element={
                <RequireRole role="ADMIN">
                  <DashboardLayout title="Administrator Console" links={ADMIN_LINKS} />
                </RequireRole>
              }
            >
              <Route index element={<AdminDashboardPage />} />
              <Route path="polls" element={<AdminPollsPage />} />
              <Route path="contestants" element={<AdminContestantsPage />} />
              <Route path="voters" element={<AdminVotersPage />} />
              <Route path="results" element={<AdminResultsPage />} />
              <Route path="audit-logs" element={<AdminAuditLogsPage />} />
              <Route path="settings" element={<AdminSettingsPage />} />
            </Route>

            <Route
              path="/voter"
              element={
                <RequireRole role="VOTER">
                  <DashboardLayout title="Voter Portal" links={VOTER_LINKS} />
                </RequireRole>
              }
            >
              <Route index element={<VoterDashboardPage />} />
              <Route path="polls" element={<VoterPollsPage />} />
              <Route path="polls/:id" element={<VoterPollDetailPage />} />
              <Route path="history" element={<VoterHistoryPage />} />
              <Route path="settings" element={<VoterSettingsPage />} />
            </Route>

            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </BrowserRouter>
      </AuthProvider>
    </ToastProvider>
  );
}
