import axios from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080/api';

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('docusphere_token');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response && error.response.status === 401) {
      localStorage.removeItem('docusphere_token');
      localStorage.removeItem('docusphere_user');
      if (window.location.pathname !== '/login' && window.location.pathname !== '/register') {
        window.location.href = '/login';
      }
    }
    return Promise.reject(error);
  }
);

// Auth Service
export const authService = {
  login: async (credentials) => {
    const response = await api.post('/auth/login', credentials);
    return response.data;
  },
  register: async (userData) => {
    const response = await api.post('/auth/register', userData);
    return response.data;
  },
  getMe: async () => {
    const response = await api.get('/auth/me');
    return response.data;
  },
};

// Smart Health Companion API Services
export const healthService = {
  // Profile
  getProfile: async () => (await api.get('/profile')).data,
  saveProfile: async (profile) => (await api.post('/profile', profile)).data,

  // Medications
  getMedications: async () => (await api.get('/medications')).data,
  addMedication: async (med) => (await api.post('/medications', med)).data,
  deleteMedication: async (id) => (await api.delete(`/medications/${id}`)).data,
  toggleDose: async (medId, doseIndex, date) =>
    (await api.post(`/medications/${medId}/toggle-dose?doseIndex=${doseIndex}${date ? `&date=${date}` : ''}`)).data,

  // Reminders & Today Schedule
  getTodaySchedule: async () => (await api.get('/reminders/today')).data,

  // Safety Engine
  getSafetyAlerts: async () => (await api.get('/safety/alerts')).data,

  // AI Medical RAG Chat
  askAi: async (query) => (await api.post('/ai/ask', { query })).data,

  // Appointments
  getAppointments: async () => (await api.get('/appointments')).data,
  addAppointment: async (appt) => (await api.post('/appointments', appt)).data,
  deleteAppointment: async (id) => (await api.delete(`/appointments/${id}`)).data,

  // Records & Summaries
  getRecords: async () => (await api.get('/records')).data,
  addRecord: async (title, content) => (await api.post('/records', { title, content })).data,
  deleteRecord: async (id) => (await api.delete(`/records/${id}`)).data,
  searchRecords: async (query) => (await api.get(`/records/search?q=${encodeURIComponent(query)}`)).data,

  // Vitals
  getVitals: async () => (await api.get('/vitals')).data,
  addVital: async (type, value) => (await api.post('/vitals', { type, value })).data,

  // Caregiver Support
  getCaregiver: async () => (await api.get('/caregiver')).data,
  saveCaregiver: async (contact) => (await api.post('/caregiver', contact)).data,
  sendCaregiverAlert: async (type) => (await api.post('/caregiver/test-alert', { type })).data,
};

export default api;
