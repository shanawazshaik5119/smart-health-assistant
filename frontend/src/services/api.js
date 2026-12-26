import axios from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_URL || '/api';

const getBrowserTimezone = () => {
  try {
    return Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
  } catch {
    return 'UTC';
  }
};

const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 30000,
  headers: { 'Content-Type': 'application/json' },
});

api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('docusphere_token');
    if (token) config.headers.Authorization = `Bearer ${token}`;
    config.headers['X-Timezone'] = getBrowserTimezone();
    return config;
  },
  (error) => Promise.reject(error)
);

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response && error.response.status === 401) {
      const url = error.config?.url || '';
      if (!url.includes('/auth/login') && !url.includes('/auth/register')) {
        localStorage.removeItem('docusphere_token');
        localStorage.removeItem('docusphere_user');
        if (window.location.pathname !== '/login' && window.location.pathname !== '/register') {
          window.location.replace('/login?expired=1');
        }
      }
    }
    return Promise.reject(error);
  }
);

export const extractApiError = (error, fallback = 'Request failed. Please try again.') =>
  error?.response?.data?.error || error?.response?.data?.message || error?.message || fallback;

export const authService = {
  login: async (credentials) => (await api.post('/auth/login', credentials)).data,
  register: async (userData) => (await api.post('/auth/register', userData)).data,
  getMe: async () => (await api.get('/auth/me')).data,
};

export const documentService = {
  getDocuments: async () => (await api.get('/documents')).data,
  uploadDocument: async (formData) =>
    (await api.post('/documents/upload', formData, { headers: { 'Content-Type': 'multipart/form-data' } })).data,
  deleteDocument: async (id) => (await api.delete(`/documents/${id}`)).data,
};

export const ragService = {
  getStatus: async () => (await api.get('/rag/status')).data,
  queryRag: async (payload) => (await api.post('/rag/query', payload)).data,
  getSessions: async () => (await api.get('/rag/sessions')).data,
  getSessionMessages: async (sessionId) => (await api.get(`/rag/sessions/${sessionId}/messages`)).data,
  deleteSession: async (sessionId) => (await api.delete(`/rag/sessions/${sessionId}`)).data,
};

export const healthService = {
  getProfile: async () => (await api.get('/profile')).data,
  saveProfile: async (profile) => (await api.post('/profile', profile)).data,
  getMedications: async () => (await api.get('/medications')).data,
  addMedication: async (med) => (await api.post('/medications', med)).data,
  updateMedication: async (id, med) => (await api.put(`/medications/${id}`, med)).data,
  deleteMedication: async (id) => (await api.delete(`/medications/${id}`)).data,
  toggleDose: async (medId, doseIndex, date) => {
    const params = new URLSearchParams({ doseIndex: String(doseIndex) });
    if (date) params.set('date', date);
    return (await api.post(`/medications/${medId}/toggle-dose?${params.toString()}`)).data;
  },
  getTodaySchedule: async () => (await api.get('/reminders/today')).data,
  getAdherenceHistory: async (days = 7) => (await api.get(`/reminders/history?days=${days}`)).data,
  getSafetyAlerts: async () => (await api.get('/safety/alerts')).data,
  getSafetyReport: async () => (await api.get('/safety/report')).data,
  askAi: async (query) => (await api.post('/ai/ask', { query })).data,
  getAppointments: async () => (await api.get('/appointments')).data,
  addAppointment: async (appt) => (await api.post('/appointments', appt)).data,
  deleteAppointment: async (id) => (await api.delete(`/appointments/${id}`)).data,
  getRecords: async () => (await api.get('/records')).data,
  addRecord: async (title, content) => (await api.post('/records', { title, content })).data,
  uploadRecord: async (file, title, indexForRag = true) => {
    const fd = new FormData();
    fd.append('file', file);
    if (title) fd.append('title', title);
    fd.append('indexForRag', String(indexForRag));
    return (await api.post('/records/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })).data;
  },
  deleteRecord: async (id) => (await api.delete(`/records/${id}`)).data,
  searchRecords: async (query) => (await api.get(`/records/search?q=${encodeURIComponent(query)}`)).data,
  getVitals: async () => (await api.get('/vitals')).data,
  addVital: async (type, value) => (await api.post('/vitals', { type, value })).data,
  deleteVital: async (id) => (await api.delete(`/vitals/${id}`)).data,
  getCaregiver: async () => (await api.get('/caregiver')).data,
  saveCaregiver: async (contact) => (await api.post('/caregiver', contact)).data,
  sendCaregiverAlert: async (type, eventKey) => (await api.post('/caregiver/test-alert', { type, eventKey })).data,
  getCaregiverAlerts: async () => (await api.get('/caregiver/alerts')).data,
};

export default api;
