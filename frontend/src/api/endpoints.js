import { http } from './httpClient';

export const authApi = {
  register: (payload) => http.post('/api/auth/register', payload).then((r) => r.data),
  login: (payload) => http.post('/api/auth/login', payload).then((r) => r.data),
  logout: () => http.post('/api/auth/logout'),
  me: () => http.get('/api/auth/me').then((r) => r.data),
  changePassword: (payload) => http.post('/api/auth/change-password', payload).then((r) => r.data),
  forgotPassword: (payload) => http.post('/api/auth/forgot-password', payload).then((r) => r.data),
  resetPassword: (payload) => http.post('/api/auth/reset-password', payload).then((r) => r.data),
  setupMfa: () => http.post('/api/auth/mfa/setup').then((r) => r.data),
  verifyEnableMfa: (payload) => http.post('/api/auth/mfa/verify-enable', payload).then((r) => r.data),
  disableMfa: (payload) => http.post('/api/auth/mfa/disable', payload).then((r) => r.data),
};

export const adminApi = {
  dashboard: () => http.get('/api/admin/dashboard').then((r) => r.data),
  listVoters: (params) => http.get('/api/admin/voters', { params }).then((r) => r.data),
  updateVoterStatus: (id, active) =>
    http.patch(`/api/admin/voters/${id}/status`, { active }).then((r) => r.data),

  listPolls: (status) =>
    http.get('/api/admin/polls', { params: status ? { status } : {} }).then((r) => r.data),
  getPollDetail: (id) => http.get(`/api/admin/polls/${id}`).then((r) => r.data),
  createPoll: (payload) => http.post('/api/admin/polls', payload).then((r) => r.data),
  updatePoll: (id, payload) => http.put(`/api/admin/polls/${id}`, payload).then((r) => r.data),
  schedulePoll: (id) => http.patch(`/api/admin/polls/${id}/schedule`).then((r) => r.data),
  openPoll: (id) => http.patch(`/api/admin/polls/${id}/open`).then((r) => r.data),
  closePoll: (id) => http.patch(`/api/admin/polls/${id}/close`).then((r) => r.data),
  archivePoll: (id) => http.patch(`/api/admin/polls/${id}/archive`).then((r) => r.data),

  listContestants: (search) =>
    http.get('/api/admin/contestants', { params: search ? { search } : {} }).then((r) => r.data),
  createContestant: (payload) => http.post('/api/admin/contestants', payload).then((r) => r.data),
  updateContestant: (id, payload) => http.put(`/api/admin/contestants/${id}`, payload).then((r) => r.data),
  deleteContestant: (id) => http.delete(`/api/admin/contestants/${id}`),
  assignContestants: (pollId, contestantIds) =>
    http.post(`/api/admin/polls/${pollId}/contestants`, { contestantIds }).then((r) => r.data),
  removeContestantFromPoll: (pollId, contestantId) =>
    http.delete(`/api/admin/polls/${pollId}/contestants/${contestantId}`),

  getPollResults: (pollId) => http.get(`/api/admin/polls/${pollId}/results`).then((r) => r.data),
  getPollParticipation: (pollId) => http.get(`/api/admin/polls/${pollId}/participation`).then((r) => r.data),
  exportPollResults: (pollId, format) =>
    http.get(`/api/admin/polls/${pollId}/results/export`, {
      params: { format },
      responseType: 'blob',
    }),
  getAuditLogs: (params) => http.get('/api/admin/audit-logs', { params }).then((r) => r.data),
};

export const voterApi = {
  dashboard: () => http.get('/api/voter/dashboard').then((r) => r.data),
  updateProfile: (payload) => http.patch('/api/voter/profile', payload).then((r) => r.data),
  listPolls: (status) =>
    http.get('/api/voter/polls', { params: status ? { status } : {} }).then((r) => r.data),
  getPollDetail: (id) => http.get(`/api/voter/polls/${id}`).then((r) => r.data),
  castVote: (pollId, contestantId) =>
    http.post(`/api/voter/polls/${pollId}/vote`, { contestantId }).then((r) => r.data),
  votingHistory: () => http.get('/api/voter/voting-history').then((r) => r.data),
  getClosedPollResults: (pollId) => http.get(`/api/voter/polls/${pollId}/results`).then((r) => r.data),
};
