import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { healthService, documentService, ragService, extractApiError } from '../services/api';
import {
  Home, Pill, Clock, AlertTriangle, MessageSquare,
  FileText, Calendar, Heart, ShieldAlert, User,
  Moon, Sun, LogOut, CheckCircle, Trash2, Send,
  Menu, X, Upload, Edit3, RefreshCw
} from 'lucide-react';

const NAV_ITEMS = [
  { id: 'dashboard', icon: <Home size={18} aria-hidden="true" />, label: 'Dashboard' },
  { id: 'medications', icon: <Pill size={18} aria-hidden="true" />, label: 'Medications' },
  { id: 'reminders', icon: <Clock size={18} aria-hidden="true" />, label: 'Reminders' },
  { id: 'safety', icon: <AlertTriangle size={18} aria-hidden="true" />, label: 'Safety Alerts' },
  { id: 'assistant', icon: <MessageSquare size={18} aria-hidden="true" />, label: 'Ask AI' },
  { id: 'records', icon: <FileText size={18} aria-hidden="true" />, label: 'Records' },
  { id: 'appointments', icon: <Calendar size={18} aria-hidden="true" />, label: 'Appointments' },
  { id: 'vitals', icon: <Heart size={18} aria-hidden="true" />, label: 'Health Monitoring' },
  { id: 'caregiver', icon: <ShieldAlert size={18} aria-hidden="true" />, label: 'Caregiver Alerts' },
  { id: 'profile', icon: <User size={18} aria-hidden="true" />, label: 'Profile' },
];

const VITAL_HINTS = {
  'Blood Pressure': 'e.g. 120/80 mmHg',
  'Blood Glucose': 'e.g. 95 mg/dL',
  'Weight': 'e.g. 70 kg',
  'Heart Rate': 'e.g. 72 bpm',
};

const isSafeHttpUrl = (val) => {
  if (!val) return false;
  try {
    const parsed = new URL(val);
    return parsed.protocol === 'https:' || parsed.protocol === 'http:';
  } catch {
    return false;
  }
};

const EMPTY_MED = { name: '', dosage: '', frequency: 'Once daily', timeSchedule: '08:00', foodInstructions: 'After meals', expiryDate: '' };

export default function SmartHealthApp() {
  const { user, logout } = useAuth();
  const [activeTab, setActiveTab] = useState('dashboard');
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [isDark, setIsDark] = useState(() => localStorage.getItem('shc_theme') === 'dark');

  const [loadingData, setLoadingData] = useState(true);
  const [banner, setBanner] = useState(null);

  const [profile, setProfile] = useState({});
  const [medications, setMedications] = useState([]);
  const [scheduleData, setScheduleData] = useState({ totalDoses: 0, takenDoses: 0, missedDoses: 0, adherencePercentage: 0, timezone: 'UTC', reminderDelivery: 'IN_APP_ONLY', schedule: [], asNeededMedications: [] });
  const [adherenceHistory, setAdherenceHistory] = useState({ overallPercentage: 0, history: [] });
  const [safetyReport, setSafetyReport] = useState({ alerts: [], disclaimer: '', knowledgeSource: '' });
  const [appointments, setAppointments] = useState([]);
  const [records, setRecords] = useState([]);
  const [recordSnippets, setRecordSnippets] = useState({});
  const [expandedRecordId, setExpandedRecordId] = useState(null);
  const [vitals, setVitals] = useState([]);
  const [caregiver, setCaregiver] = useState({ name: '', phone: '', email: '', notifyOnMissedDose: false });
  const [caregiverAlerts, setCaregiverAlerts] = useState([]);
  const [documents, setDocuments] = useState([]);
  const [ragStatus, setRagStatus] = useState(null);

  const [chatMessages, setChatMessages] = useState([
    { role: 'ai', text: 'Hello! I am your Smart Health Companion medical information assistant. I search the built-in educational knowledge base and your own uploaded documents. Informational only — not a substitute for professional medical advice.' },
  ]);
  const [chatInput, setChatInput] = useState('');
  const [chatLoading, setChatLoading] = useState(false);

  const [newMed, setNewMed] = useState(EMPTY_MED);
  const [editingMedId, setEditingMedId] = useState(null);
  const [newAppt, setNewAppt] = useState({ doctorName: '', appointmentDate: '', appointmentTime: '', notes: '' });
  const [newRecord, setNewRecord] = useState({ title: '', content: '' });
  const [recordFile, setRecordFile] = useState(null);
  const [recordFileTitle, setRecordFileTitle] = useState('');
  const [indexRecordForRag, setIndexRecordForRag] = useState(true);
  const [uploadingRecord, setUploadingRecord] = useState(false);
  const [recordQuery, setRecordQuery] = useState('');
  const [classifiedIntent, setClassifiedIntent] = useState('');
  const [searchActive, setSearchActive] = useState(false);
  const [newVital, setNewVital] = useState({ type: 'Blood Pressure', value: '' });
  const [caregiverMsg, setCaregiverMsg] = useState(null);
  const [profileSavedMsg, setProfileSavedMsg] = useState(null);

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', isDark ? 'dark' : 'light');
  }, [isDark]);

  const showBanner = useCallback((type, text) => setBanner({ type, text }), []);

  const refreshAllData = useCallback(async () => {
    setLoadingData(true);
    try {
      const [prof, meds, sched, hist, safety, appts, recs, vits, cg, cgAlerts, docs, rStat] = await Promise.all([
        healthService.getProfile(), healthService.getMedications(), healthService.getTodaySchedule(),
        healthService.getAdherenceHistory(7), healthService.getSafetyReport(), healthService.getAppointments(),
        healthService.getRecords(), healthService.getVitals(), healthService.getCaregiver(),
        healthService.getCaregiverAlerts(), documentService.getDocuments(), ragService.getStatus(),
      ]);
      setProfile(prof || {}); setMedications(meds || []);
      setScheduleData(sched || { totalDoses: 0, takenDoses: 0, missedDoses: 0, adherencePercentage: 0, schedule: [], asNeededMedications: [] });
      setAdherenceHistory(hist || { overallPercentage: 0, history: [] });
      setSafetyReport(safety || { alerts: [], disclaimer: '', knowledgeSource: '' });
      setAppointments(appts || []); setRecords(recs || []); setRecordSnippets({}); setSearchActive(false);
      setVitals(vits || []); setCaregiver(cg || { name: '', phone: '', email: '', notifyOnMissedDose: false });
      setCaregiverAlerts(cgAlerts || []); setDocuments(docs || []); setRagStatus(rStat || null);
    } catch (e) {
      showBanner('danger', extractApiError(e, 'Unable to load your health data from the server.'));
    } finally {
      setLoadingData(false);
    }
  }, [showBanner]);

  useEffect(() => { refreshAllData(); }, [refreshAllData]);

  const toggleTheme = () => {
    const next = !isDark;
    setIsDark(next);
    localStorage.setItem('shc_theme', next ? 'dark' : 'light');
  };

  const selectTab = (id) => { setActiveTab(id); setMobileMenuOpen(false); };

  const handleSaveMed = async (e) => {
    e.preventDefault();
    if (!newMed.name.trim() || !newMed.dosage.trim()) { showBanner('warn', 'Medication name and dosage are required.'); return; }
    try {
      if (editingMedId) { await healthService.updateMedication(editingMedId, newMed); showBanner('ok', 'Medication updated.'); }
      else { await healthService.addMedication(newMed); showBanner('ok', 'Medication added to your routine.'); }
      setNewMed(EMPTY_MED); setEditingMedId(null); await refreshAllData();
    } catch (err) { showBanner('danger', extractApiError(err, 'Failed to save medication.')); }
  };

  const startEditMed = (m) => {
    setEditingMedId(m.id);
    setNewMed({ name: m.name || '', dosage: m.dosage || '', frequency: m.frequency || 'Once daily', timeSchedule: m.timeSchedule || '08:00', foodInstructions: m.foodInstructions || 'After meals', expiryDate: m.expiryDate || '' });
  };

  const handleDeleteMed = async (id, name) => {
    if (!window.confirm(`Remove "${name}" and its dose logs from your schedule?`)) return;
    try {
      await healthService.deleteMedication(id);
      if (editingMedId === id) { setEditingMedId(null); setNewMed(EMPTY_MED); }
      showBanner('ok', `"${name}" removed.`); await refreshAllData();
    } catch (err) { showBanner('danger', extractApiError(err, 'Failed to delete medication.')); }
  };

  const handleToggleDose = async (medId, doseIndex) => {
    try { await healthService.toggleDose(medId, doseIndex); await refreshAllData(); }
    catch (err) { showBanner('danger', extractApiError(err, 'Could not update dose log.')); }
  };

  const handleAddAppt = async (e) => {
    e.preventDefault();
    try { await healthService.addAppointment(newAppt); setNewAppt({ doctorName: '', appointmentDate: '', appointmentTime: '', notes: '' }); showBanner('ok', 'Appointment scheduled.'); await refreshAllData(); }
    catch (err) { showBanner('danger', extractApiError(err, 'Failed to schedule appointment.')); }
  };

  const handleDeleteAppt = async (id, doctor) => {
    if (!window.confirm(`Remove appointment with ${doctor}?`)) return;
    try { await healthService.deleteAppointment(id); showBanner('ok', 'Appointment removed.'); await refreshAllData(); }
    catch (err) { showBanner('danger', extractApiError(err, 'Failed to remove appointment.')); }
  };

  const handleAddRecord = async (e) => {
    e.preventDefault();
    if (!newRecord.title.trim()) return;
    try { await healthService.addRecord(newRecord.title.trim(), newRecord.content); setNewRecord({ title: '', content: '' }); showBanner('ok', 'Medical record saved with content-based extractive summary.'); await refreshAllData(); }
    catch (err) { showBanner('danger', extractApiError(err, 'Failed to save medical record.')); }
  };

  const handleUploadRecord = async (e) => {
    e.preventDefault();
    if (!recordFile) return;
    setUploadingRecord(true);
    try {
      const res = await healthService.uploadRecord(recordFile, recordFileTitle.trim(), indexRecordForRag);
      setRecordFile(null); setRecordFileTitle('');
      const el = document.getElementById('record-file-input');
      if (el) el.value = '';
      showBanner('ok', `Uploaded and summarized (${res.fileType.toUpperCase()}, ${res.pageCount} page(s))${res.indexedDocumentId ? ' and indexed for Ask AI.' : '.'}`);
      await refreshAllData();
    } catch (err) { showBanner('danger', extractApiError(err, 'Failed to process uploaded medical document.')); }
    finally { setUploadingRecord(false); }
  };

  const handleDeleteRecord = async (id, title) => {
    if (!window.confirm(`Delete medical record "${title}"?`)) return;
    try { await healthService.deleteRecord(id); showBanner('ok', 'Medical record removed.'); await refreshAllData(); }
    catch (err) { showBanner('danger', extractApiError(err, 'Failed to delete medical record.')); }
  };

  const handleSearchRecords = async (e) => {
    e.preventDefault();
    try {
      const res = await healthService.searchRecords(recordQuery);
      setClassifiedIntent(res.intent); setRecords(res.records || []); setRecordSnippets(res.snippets || {}); setSearchActive(Boolean(recordQuery.trim()));
    } catch (err) { showBanner('danger', extractApiError(err, 'Search failed.')); }
  };

  const handleClearSearch = async () => { setRecordQuery(''); setClassifiedIntent(''); setRecordSnippets({}); setSearchActive(false); await refreshAllData(); };

  const handleAddVital = async (e) => {
    e.preventDefault();
    if (!newVital.value.trim()) return;
    try { await healthService.addVital(newVital.type, newVital.value.trim()); setNewVital({ ...newVital, value: '' }); showBanner('ok', 'Vital sign reading logged.'); await refreshAllData(); }
    catch (err) { showBanner('danger', extractApiError(err, 'Failed to log vital sign.')); }
  };

  const handleDeleteVital = async (id) => {
    if (!window.confirm('Delete this vital sign reading?')) return;
    try { await healthService.deleteVital(id); await refreshAllData(); }
    catch (err) { showBanner('danger', extractApiError(err, 'Failed to delete vital sign.')); }
  };

  const handleSaveCaregiver = async (e) => {
    e.preventDefault(); setCaregiverMsg(null);
    try { await healthService.saveCaregiver(caregiver); setCaregiverMsg({ type: 'ok', text: 'Caregiver contact and consent preferences saved.' }); await refreshAllData(); }
    catch (err) { setCaregiverMsg({ type: 'danger', text: extractApiError(err, 'Failed to save caregiver contact.') }); }
  };

  const handleSendTestAlert = async () => {
    setCaregiverMsg(null);
    try {
      const res = await healthService.sendCaregiverAlert('Missed Dose Alert', `test-alert-${Date.now()}`);
      setCaregiverMsg({ type: res.success ? (res.simulated ? 'warn' : 'ok') : 'danger', text: `[${res.deliveryStatus}] ${res.message}` });
      await refreshAllData();
    } catch (err) { setCaregiverMsg({ type: 'danger', text: extractApiError(err, 'Alert dispatch failed.') }); }
  };

  const handleSaveProfile = async (e) => {
    e.preventDefault(); setProfileSavedMsg(null);
    if (profile.profileImageUrl && !isSafeHttpUrl(profile.profileImageUrl)) {
      setProfileSavedMsg({ type: 'danger', text: 'Profile image URL must start with http:// or https://.' }); return;
    }
    try {
      await healthService.saveProfile({ ...profile, age: profile.age === '' || profile.age == null ? null : Number(profile.age) });
      setProfileSavedMsg({ type: 'ok', text: 'Profile saved successfully.' }); await refreshAllData();
    } catch (err) { setProfileSavedMsg({ type: 'danger', text: extractApiError(err, 'Failed to save profile.') }); }
  };

  const handleDeleteIndexedDoc = async (id, title) => {
    if (!window.confirm(`Remove "${title}" from your Ask AI document store?`)) return;
    try { await documentService.deleteDocument(id); await refreshAllData(); }
    catch (err) { showBanner('danger', extractApiError(err, 'Failed to delete document.')); }
  };

  const handleSendChat = async (e) => {
    e.preventDefault();
    if (!chatInput.trim() || chatLoading) return;
    const q = chatInput.trim(); setChatInput('');
    setChatMessages((prev) => [...prev, { role: 'user', text: q }]); setChatLoading(true);
    try {
      const res = await healthService.askAi(q);
      setChatMessages((prev) => [...prev, { role: 'ai', text: res.answer, citations: res.citations || [], latencyMs: res.latencyMs, embeddingMode: res.embeddingMode, generationMode: res.generationMode, fallbackUsed: res.fallbackUsed, insufficientEvidence: res.insufficientEvidence }]);
    } catch (err) {
      setChatMessages((prev) => [...prev, { role: 'ai', text: extractApiError(err, 'Could not query the medical knowledge assistant.') }]);
    } finally { setChatLoading(false); }
  };

  const safetyAlerts = safetyReport.alerts || [];

  return (
    <div className="shc-shell">
      <aside className={`shc-sidebar ${mobileMenuOpen ? '' : 'collapsed'}`} aria-label="Primary navigation">
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', padding: '4px 8px 14px' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', fontWeight: 800, color: 'var(--brand)', fontSize: '15px' }}>
            <span style={{ width: '10px', height: '10px', borderRadius: '50%', background: 'var(--brand)', display: 'inline-block' }} />
            Smart Health <span className="tag">SHC</span>
          </div>
          <button type="button" className="btn secondary small shc-mobile-toggle" onClick={() => setMobileMenuOpen(!mobileMenuOpen)} aria-label={mobileMenuOpen ? 'Close menu' : 'Open menu'} aria-expanded={mobileMenuOpen}>
            {mobileMenuOpen ? <X size={16} /> : <Menu size={16} />}
          </button>
        </div>

        <div className="shc-nav-list" style={{ display: 'flex', flexDirection: 'column', gap: '4px', flex: 1 }}>
          {NAV_ITEMS.map((item) => {
            const isActive = activeTab === item.id;
            return (
              <button type="button" key={item.id} onClick={() => selectTab(item.id)} aria-current={isActive ? 'page' : undefined} className={`shc-nav-btn ${isActive ? 'active' : ''}`}>
                <span style={{ width: '18px', display: 'inline-flex', justifyContent: 'center' }}>{item.icon}</span>
                <span>{item.label}</span>
                {item.id === 'safety' && safetyAlerts.length > 0 && (
                  <span style={{ marginLeft: 'auto', background: isActive ? '#fff' : 'var(--danger)', color: isActive ? 'var(--danger)' : '#fff', fontSize: '10px', padding: '2px 6px', borderRadius: '10px', fontWeight: 700 }}>{safetyAlerts.length}</span>
                )}
              </button>
            );
          })}

          <div style={{ marginTop: 'auto', paddingTop: '14px', borderTop: '1px solid var(--border)', display: 'flex', flexDirection: 'column', gap: '6px' }}>
            <Link to="/documents" className="btn secondary small" style={{ justifyContent: 'center' }}><FileText size={13} aria-hidden="true" /> Full Document Manager</Link>
            <div style={{ fontSize: '11px', color: 'var(--muted)', padding: '2px 8px' }}>Batch CSE-C13 · GPREC</div>
            <button type="button" onClick={logout} className="btn danger-outline small" style={{ width: '100%', justifyContent: 'center' }}><LogOut size={14} aria-hidden="true" /> Sign Out</button>
          </div>
        </div>
      </aside>

      <main className="shc-main">
        <header style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '18px', flexWrap: 'wrap', gap: '10px' }}>
          <div>
            <h1 style={{ fontSize: '20px', fontWeight: 700, margin: 0 }}>{NAV_ITEMS.find((n) => n.id === activeTab)?.label}</h1>
            <span className="small">Smart Health Companion · Personal Medical Hub</span>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px', flexWrap: 'wrap' }}>
            <button type="button" onClick={refreshAllData} className="btn secondary small" disabled={loadingData}><RefreshCw size={14} aria-hidden="true" /> Refresh</button>
            <button type="button" onClick={toggleTheme} className="btn secondary small">{isDark ? <Sun size={14} aria-hidden="true" /> : <Moon size={14} aria-hidden="true" />}{isDark ? 'Light' : 'Dark'}</button>
            <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
              <div style={{ width: '32px', height: '32px', borderRadius: '50%', background: 'var(--brand)', color: '#fff', display: 'flex', alignItems: 'center', justifyContent: 'center', fontSize: '13px', fontWeight: 'bold' }}>
                {(user?.fullName || user?.username || 'U').charAt(0).toUpperCase()}
              </div>
              <div style={{ fontSize: '13px', lineHeight: '1.2' }}>
                <div style={{ fontWeight: 600 }}>{user?.fullName || user?.username}</div>
                <div style={{ fontSize: '11px', color: 'var(--muted)' }}>{user?.email}</div>
              </div>
            </div>
          </div>
        </header>

        {banner && (
          <div className={`alert ${banner.type}`} role="status" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '10px', marginBottom: '16px' }}>
            <p style={{ color: 'var(--text)', fontWeight: 500 }}>{banner.text}</p>
            <button type="button" className="btn secondary small" onClick={() => setBanner(null)}>Dismiss</button>
          </div>
        )}
        {loadingData && <div className="small" style={{ marginBottom: '12px' }}>Loading your latest health records...</div>}

        {activeTab === 'dashboard' && (
          <div>
            <div className="grid">
              <div className="card stat"><div className="num" style={{ color: 'var(--brand)' }}>{scheduleData.totalDoses}</div><div className="lbl">Scheduled doses today</div></div>
              <div className="card stat"><div className="num" style={{ color: 'var(--accent)' }}>{scheduleData.totalDoses > 0 ? `${scheduleData.adherencePercentage}%` : '—'}</div><div className="lbl">Today&apos;s Adherence</div></div>
              <div className="card stat"><div className="num" style={{ color: 'var(--brand-dark)' }}>{adherenceHistory.totalDoses > 0 ? `${adherenceHistory.overallPercentage}%` : '—'}</div><div className="lbl">7-Day Adherence</div></div>
              <div className="card stat"><div className="num" style={{ color: safetyAlerts.length > 0 ? 'var(--danger)' : 'var(--muted)' }}>{safetyAlerts.length}</div><div className="lbl">Active safety alerts</div></div>
              <div className="card stat"><div className="num" style={{ color: 'var(--brand-dark)' }}>{appointments.length}</div><div className="lbl">Upcoming appointments</div></div>
            </div>
            {scheduleData.missedDoses > 0 && (
              <div className="alert warn" role="alert">
                <h3>In-App Reminder: {scheduleData.missedDoses} dose(s) past scheduled time today</h3>
                <p>Review the Reminders tab to log taken doses. Reminders are in-app only (no external SMS/push delivery).</p>
              </div>
            )}
            <div className="card" style={{ marginBottom: '16px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px', flexWrap: 'wrap', gap: '6px' }}>
                <h2 style={{ fontSize: '15px', margin: 0 }}>Today&apos;s Medication Schedule</h2>
                <span className="small">{scheduleData.date} ({scheduleData.timezone})</span>
              </div>
              <div className="list">
                {scheduleData.schedule.length > 0 ? scheduleData.schedule.map((item) => (
                  <div key={item.id} className="row">
                    <div><strong>{item.name}</strong> <span className="meta">{item.dosage} · {item.frequency} · {item.time} · {item.foodInstructions}</span></div>
                    <span className={`tag ${item.allTaken ? '' : item.anyMissed ? 'danger' : 'warn'}`}>{item.allTaken ? 'Taken' : item.anyMissed ? 'Missed' : 'Pending'}</span>
                  </div>
                )) : <p className="small">No scheduled medications for today. Add medications under the Medications tab.</p>}
              </div>
            </div>
            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '10px' }}>Recent Safety &amp; Interaction Alerts</h2>
              {safetyAlerts.length > 0 ? safetyAlerts.slice(0, 3).map((a, i) => (
                <div key={i} className={`alert ${a.level}`}><h3>{a.title} <span className={`tag ${a.level}`}>{a.severity}</span></h3><p>{a.note}</p></div>
              )) : <p className="small">No alerts triggered by the built-in advisory rule set. Absence of an alert does not guarantee safety.</p>}
            </div>
          </div>
        )}

        {activeTab === 'medications' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>{editingMedId ? 'Edit Medication' : 'Add Medication to Schedule'}</h2>
              <form onSubmit={handleSaveMed} style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', alignItems: 'center' }}>
                <input type="text" aria-label="Medicine name" placeholder="Medicine name (e.g. Metformin)" value={newMed.name} onChange={(e) => setNewMed({ ...newMed, name: e.target.value })} required />
                <input type="text" aria-label="Dosage" placeholder="Dosage (e.g. 500mg)" value={newMed.dosage} onChange={(e) => setNewMed({ ...newMed, dosage: e.target.value })} required />
                <select aria-label="Frequency" value={newMed.frequency} onChange={(e) => setNewMed({ ...newMed, frequency: e.target.value })}>
                  <option>Once daily</option><option>Twice daily</option><option>Three times daily</option><option>As needed</option>
                </select>
                <input type="time" aria-label="Scheduled time" value={newMed.timeSchedule} onChange={(e) => setNewMed({ ...newMed, timeSchedule: e.target.value })} disabled={newMed.frequency === 'As needed'} />
                <input type="text" aria-label="Food instructions" placeholder="Food instructions" value={newMed.foodInstructions} onChange={(e) => setNewMed({ ...newMed, foodInstructions: e.target.value })} />
                <input type="date" aria-label="Expiry date" value={newMed.expiryDate} onChange={(e) => setNewMed({ ...newMed, expiryDate: e.target.value })} />
                <button className="btn" type="submit">{editingMedId ? 'Save Changes' : 'Add Medication'}</button>
                {editingMedId && <button type="button" className="btn secondary" onClick={() => { setEditingMedId(null); setNewMed(EMPTY_MED); }}>Cancel</button>}
              </form>
            </div>
            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Current Medication Routine</h2>
              <div className="table-scroll">
                <table>
                  <thead><tr><th>Name</th><th>Dosage</th><th>Frequency</th><th>Time</th><th>Instructions</th><th>Expiry</th><th>Actions</th></tr></thead>
                  <tbody>
                    {medications.length > 0 ? medications.map((m) => (
                      <tr key={m.id}>
                        <td><strong>{m.name}</strong></td><td>{m.dosage}</td>
                        <td><span className={`tag ${m.frequency === 'As needed' ? 'mild' : ''}`}>{m.frequency}</span></td>
                        <td>{m.frequency === 'As needed' ? 'PRN' : m.timeSchedule}</td><td>{m.foodInstructions || '—'}</td><td>{m.expiryDate || 'N/A'}</td>
                        <td><div style={{ display: 'flex', gap: '6px' }}>
                          <button type="button" className="btn secondary small" onClick={() => startEditMed(m)}><Edit3 size={12} aria-hidden="true" /> Edit</button>
                          <button type="button" className="btn danger-outline small" onClick={() => handleDeleteMed(m.id, m.name)}><Trash2 size={12} aria-hidden="true" /> Remove</button>
                        </div></td>
                      </tr>
                    )) : <tr><td colSpan={7} className="small" style={{ textAlign: 'center', padding: '20px' }}>No medications registered yet.</td></tr>}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        )}

        {activeTab === 'reminders' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px' }}>
                <h2 style={{ fontSize: '15px', margin: 0 }}>Today&apos;s Adherence Tracker</h2>
                <span className="tag mild">In-app reminders only · {scheduleData.timezone}</span>
              </div>
              <div className="progressbar" style={{ margin: '10px 0' }} role="progressbar" aria-valuenow={scheduleData.adherencePercentage} aria-valuemin={0} aria-valuemax={100}>
                <div style={{ width: `${scheduleData.adherencePercentage}%` }} />
              </div>
              <p className="small">
                {scheduleData.totalDoses > 0
                  ? `${scheduleData.takenDoses} of ${scheduleData.totalDoses} scheduled doses recorded today (${scheduleData.adherencePercentage}%)${scheduleData.missedDoses > 0 ? ` · ${scheduleData.missedDoses} past scheduled time` : ''}`
                  : 'Add scheduled medications to start tracking daily adherence. As-needed (PRN) medicines are tracked separately.'}
              </p>
              {adherenceHistory.history && adherenceHistory.history.length > 0 && (
                <div style={{ marginTop: '16px', paddingTop: '12px', borderTop: '1px solid var(--border)' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                    <strong style={{ fontSize: '13px' }}>Last 7 Days Adherence</strong>
                    <span className="small">Overall: <strong>{adherenceHistory.overallPercentage}%</strong></span>
                  </div>
                  <div className="adherence-bars" aria-label="Seven day adherence bar chart">
                    {adherenceHistory.history.map((day) => (
                      <div key={day.date} className="adherence-col" title={`${day.date}: ${day.takenDoses}/${day.totalDoses} (${day.adherencePercentage}%)`}>
                        <span className="small" style={{ fontSize: '11px' }}>{day.totalDoses > 0 ? `${day.adherencePercentage}%` : '—'}</span>
                        <div className="adherence-bar-track"><div className="adherence-bar-fill" style={{ height: `${day.totalDoses > 0 ? day.adherencePercentage : 0}%` }} /></div>
                        <span className="small" style={{ fontSize: '11px', fontWeight: 600 }}>{day.dayLabel}</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Mark Today&apos;s Scheduled Doses</h2>
              <div className="list">
                {scheduleData.schedule.length > 0 ? scheduleData.schedule.map((m) => (
                  <div key={m.id}>
                    {m.doses.map((taken, idx) => {
                      const status = m.statuses?.[idx] || (taken ? 'TAKEN' : 'PENDING');
                      const slotTime = m.slotTimes?.[idx] || m.time;
                      return (
                        <div key={idx} className="row" style={{ marginBottom: '8px' }}>
                          <div><strong>{m.name}</strong> <span className="meta">{m.dosage} · {slotTime} {m.doses.length > 1 ? `· Dose ${idx + 1} of ${m.doses.length}` : ''}</span> <span className={`tag ${status === 'TAKEN' ? '' : status === 'MISSED' ? 'danger' : 'warn'}`}>{status}</span></div>
                          <button type="button" className={`btn ${taken ? 'secondary' : ''} small`} onClick={() => handleToggleDose(m.id, idx)}>{taken ? '✓ Taken (Undo)' : 'Mark Taken'}</button>
                        </div>
                      );
                    })}
                  </div>
                )) : <p className="small">No scheduled medications configured.</p>}
              </div>
            </div>
            {scheduleData.asNeededMedications && scheduleData.asNeededMedications.length > 0 && (
              <div className="card">
                <h2 style={{ fontSize: '15px', marginBottom: '10px' }}>As Needed (PRN) Medications</h2>
                <p className="small" style={{ marginBottom: '10px' }}>Excluded from scheduled adherence percentages so your compliance score remains accurate.</p>
                <div className="list">
                  {scheduleData.asNeededMedications.map((m) => (
                    <div key={m.id} className="row">
                      <div><strong>{m.name}</strong> <span className="meta">{m.dosage} · As needed</span></div>
                      <button type="button" className={`btn ${m.takenToday ? 'secondary' : ''} small`} onClick={() => handleToggleDose(m.id, 0)}>{m.takenToday ? 'Logged Today (Undo)' : 'Log PRN Dose'}</button>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
        )}

        {activeTab === 'safety' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '6px' }}>Rule-Based Medication Safety Checker</h2>
              <p className="small">Checks your current medications against your recorded allergies, conditions, duplicate entries, expiry dates, and a curated subset of interaction rules.</p>
              <div className="alert mild" style={{ marginTop: '10px', marginBottom: 0 }}>
                <p><strong>Important Disclaimer:</strong> {safetyReport.disclaimer || 'Advisory only — not a comprehensive drug-interaction database. Absence of an alert does not prove a medicine is safe. Always consult a pharmacist or prescriber.'}</p>
              </div>
            </div>
            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Active Alerts ({safetyAlerts.length})</h2>
              {safetyAlerts.length > 0 ? safetyAlerts.map((a, i) => (
                <div key={i} className={`alert ${a.level}`}>
                  <h3>{a.title} <span className={`tag ${a.level}`}>{a.severity}</span>{a.ruleId && <span className="small" style={{ fontWeight: 400 }}>({a.ruleId})</span>}</h3>
                  <p>{a.note}</p>
                  {a.recommendation && <p style={{ marginTop: '4px', color: 'var(--text)' }}><strong>Next step:</strong> {a.recommendation}</p>}
                  {a.source && <p style={{ marginTop: '4px', fontSize: '11px' }}><strong>Basis:</strong> {a.source}</p>}
                </div>
              )) : (
                <div style={{ padding: '20px', textAlign: 'center' }}>
                  <CheckCircle size={32} color="var(--brand)" style={{ margin: '0 auto 8px' }} aria-hidden="true" />
                  <p className="small">No alerts triggered by the built-in rule set. Always confirm new or changed medicines with a pharmacist or prescriber.</p>
                </div>
              )}
            </div>
          </div>
        )}

        {activeTab === 'assistant' && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
            <div className="card">
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px', marginBottom: '10px' }}>
                <h2 style={{ fontSize: '15px', margin: 0 }}>Medical Information Assistant (RAG)</h2>
                {ragStatus && (
                  <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                    <span className={`tag ${ragStatus.semanticEmbeddingsActive ? '' : 'warn'}`}>Embeddings: {ragStatus.embeddingProvider}</span>
                    <span className={`tag ${ragStatus.llmGenerationActive ? '' : 'warn'}`}>Generator: {ragStatus.llmProvider === 'none' ? 'extractive fallback' : ragStatus.llmProvider}</span>
                  </div>
                )}
              </div>
              <p className="small" style={{ marginBottom: '12px' }}>Retrieves evidence strictly from the built-in educational knowledge base and your own uploaded documents ({documents.length} private doc(s)).</p>
              <div style={{ background: 'var(--bg)', border: '1px solid var(--border)', borderRadius: '10px', padding: '14px', height: '380px', overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: '12px' }}>
                {chatMessages.map((m, i) => {
                  const isUser = m.role === 'user';
                  return (
                    <div key={i} style={{ maxWidth: '88%', alignSelf: isUser ? 'flex-end' : 'flex-start', background: isUser ? 'var(--brand)' : 'var(--card)', border: isUser ? 'none' : '1px solid var(--border)', color: isUser ? '#fff' : 'var(--text)', padding: '10px 14px', borderRadius: '10px', fontSize: '13px', lineHeight: '1.5', whiteSpace: 'pre-wrap' }}>
                      {m.text}
                      {!isUser && m.generationMode && (
                        <div style={{ marginTop: '6px', display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                          <span className="tag mild">{m.embeddingMode}</span>
                          <span className={`tag ${m.generationMode === 'extractive_fallback' || m.insufficientEvidence ? 'warn' : ''}`}>{m.generationMode}</span>
                          {typeof m.latencyMs === 'number' && <span className="small">{m.latencyMs} ms</span>}
                        </div>
                      )}
                      {m.citations && m.citations.length > 0 && (
                        <div style={{ marginTop: '8px', paddingTop: '8px', borderTop: '1px solid var(--border)', fontSize: '11px', color: 'var(--muted)' }}>
                          <strong>Retrieved Sources:</strong>
                          {m.citations.map((c, ci) => <div key={ci} style={{ marginTop: '2px' }}>• [Source {ci + 1}] {c.topic} — {c.source} ({c.similarity}% match)</div>)}
                        </div>
                      )}
                    </div>
                  );
                })}
                {chatLoading && <div className="small" style={{ alignSelf: 'flex-start', padding: '6px 10px' }}>Searching authorized knowledge sources...</div>}
              </div>
              <form onSubmit={handleSendChat} style={{ display: 'flex', gap: '8px', marginTop: '12px' }}>
                <input type="text" aria-label="Ask a medical information question" placeholder="e.g. What is metformin used for? Or ask about your uploaded lab report..." value={chatInput} onChange={(e) => setChatInput(e.target.value)} style={{ flex: 1 }} />
                <button className="btn" type="submit" disabled={chatLoading || !chatInput.trim()}><Send size={14} aria-hidden="true" /> Ask AI</button>
              </form>
            </div>
            {documents.length > 0 && (
              <div className="card">
                <h3 style={{ fontSize: '14px', marginBottom: '10px' }}>Your Private Indexed Documents</h3>
                <div className="list">
                  {documents.map((d) => (
                    <div key={d.id} className="row">
                      <div><strong>{d.title}</strong> <span className="meta">{d.fileType?.toUpperCase()} · {d.totalChunks} chunks</span></div>
                      <button type="button" className="btn danger-outline small" onClick={() => handleDeleteIndexedDoc(d.id, d.title)}>Remove</button>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
        )}

        {activeTab === 'records' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '10px' }}>Upload Medical Document (PDF, DOCX, TXT, MD)</h2>
              <form onSubmit={handleUploadRecord} style={{ display: 'flex', flexDirection: 'column', gap: '10px' }}>
                <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', alignItems: 'center' }}>
                  <input id="record-file-input" type="file" accept=".pdf,.docx,.txt,.md" aria-label="Choose medical document" onChange={(e) => setRecordFile(e.target.files?.[0] || null)} />
                  <input type="text" placeholder="Optional title" aria-label="Document title" value={recordFileTitle} onChange={(e) => setRecordFileTitle(e.target.value)} />
                </div>
                <label className="small" style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                  <input type="checkbox" checked={indexRecordForRag} onChange={(e) => setIndexRecordForRag(e.target.checked)} />
                  Also index this document privately for Ask AI retrieval
                </label>
                <button className="btn" type="submit" disabled={!recordFile || uploadingRecord} style={{ alignSelf: 'flex-start' }}><Upload size={14} aria-hidden="true" />{uploadingRecord ? 'Processing...' : 'Upload, Extract & Summarize'}</button>
                <span className="small">Note: Text-based PDFs are supported. Scanned/image-only PDFs require OCR (not enabled in this build).</span>
              </form>
            </div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '10px' }}>Or Paste Clinical Notes / Report Text</h2>
              <form onSubmit={handleAddRecord} style={{ display: 'flex', flexDirection: 'column', gap: '10px' }}>
                <input type="text" aria-label="Record title" placeholder="Document Title (e.g. Complete Blood Count - Oct 2026)" value={newRecord.title} onChange={(e) => setNewRecord({ ...newRecord, title: e.target.value })} required />
                <textarea rows={4} aria-label="Report text" placeholder="Paste report text to extract measurements, abnormal flags, dates, and recommendations..." value={newRecord.content} onChange={(e) => setNewRecord({ ...newRecord, content: e.target.value })} />
                <button className="btn" type="submit" style={{ alignSelf: 'flex-start' }}>Summarize &amp; Save</button>
              </form>
            </div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '10px' }}>Search Record Titles &amp; Full Extracted Content</h2>
              <form onSubmit={handleSearchRecords} style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                <input type="text" aria-label="Search medical records" placeholder="e.g. glucose, hemoglobin, penicillin, blood test..." value={recordQuery} onChange={(e) => setRecordQuery(e.target.value)} style={{ flex: 1, minWidth: '200px' }} />
                <button className="btn secondary" type="submit">Search</button>
                {searchActive && <button className="btn secondary" type="button" onClick={handleClearSearch}>Clear</button>}
              </form>
              {classifiedIntent && <p className="small" style={{ color: 'var(--brand)', marginTop: '8px' }}>Query Intent: <strong>{classifiedIntent}</strong> · Matches: <strong>{records.length}</strong></p>}
            </div>
            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Saved Medical Records</h2>
              <div className="list">
                {records.length > 0 ? records.map((r) => {
                  const isOpen = expandedRecordId === r.id;
                  return (
                    <div key={r.id} className="row" style={{ flexDirection: 'column', alignItems: 'flex-start' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', width: '100%', gap: '8px', flexWrap: 'wrap' }}>
                        <div><strong>{r.title}</strong> <span className="tag mild">{r.documentType}</span></div>
                        <div style={{ display: 'flex', gap: '6px' }}>
                          {r.rawContent && <button type="button" className="btn secondary small" onClick={() => setExpandedRecordId(isOpen ? null : r.id)}>{isOpen ? 'Hide Original' : 'View Original'}</button>}
                          <button type="button" className="btn danger-outline small" onClick={() => handleDeleteRecord(r.id, r.title)}>Remove</button>
                        </div>
                      </div>
                      <pre style={{ margin: '6px 0 0', whiteSpace: 'pre-wrap', fontFamily: 'inherit', fontSize: '12px', color: 'var(--text)', lineHeight: 1.45 }}>{r.summary}</pre>
                      {recordSnippets[r.id] && <div className="small" style={{ background: 'var(--ok-bg)', padding: '6px 8px', borderRadius: '6px', width: '100%' }}><strong>Content match:</strong> {recordSnippets[r.id]}</div>}
                      {isOpen && r.rawContent && <pre style={{ width: '100%', maxHeight: '220px', overflowY: 'auto', background: 'var(--bg)', padding: '10px', borderRadius: '6px', border: '1px solid var(--border)', whiteSpace: 'pre-wrap', fontSize: '12px' }}>{r.rawContent}</pre>}
                    </div>
                  );
                }) : <p className="small">No matching medical records found.</p>}
              </div>
            </div>
          </div>
        )}

        {activeTab === 'appointments' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '10px' }}>Schedule Doctor Appointment</h2>
              <form onSubmit={handleAddAppt} style={{ display: 'flex', gap: '10px', flexWrap: 'wrap' }}>
                <input type="text" aria-label="Doctor name" placeholder="Doctor Name (e.g. Dr. Rao)" value={newAppt.doctorName} onChange={(e) => setNewAppt({ ...newAppt, doctorName: e.target.value })} required />
                <input type="date" aria-label="Appointment date" value={newAppt.appointmentDate} onChange={(e) => setNewAppt({ ...newAppt, appointmentDate: e.target.value })} required />
                <input type="time" aria-label="Appointment time" value={newAppt.appointmentTime} onChange={(e) => setNewAppt({ ...newAppt, appointmentTime: e.target.value })} required />
                <input type="text" aria-label="Appointment notes" placeholder="Optional notes" value={newAppt.notes} onChange={(e) => setNewAppt({ ...newAppt, notes: e.target.value })} />
                <button className="btn" type="submit">Add Appointment</button>
              </form>
            </div>
            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Upcoming Appointments</h2>
              <div className="list">
                {appointments.length > 0 ? appointments.map((a) => (
                  <div key={a.id} className="row">
                    <div><strong>{a.doctorName}</strong> <span className="meta">{a.appointmentDate} · {a.appointmentTime}</span>{a.notes && <div className="small">{a.notes}</div>}</div>
                    <button type="button" className="btn danger-outline small" onClick={() => handleDeleteAppt(a.id, a.doctorName)}>Remove</button>
                  </div>
                )) : <p className="small">No upcoming appointments scheduled.</p>}
              </div>
            </div>
          </div>
        )}

        {activeTab === 'vitals' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '10px' }}>Log Vital Sign Reading</h2>
              <form onSubmit={handleAddVital} style={{ display: 'flex', gap: '10px', flexWrap: 'wrap' }}>
                <select aria-label="Vital sign type" value={newVital.type} onChange={(e) => setNewVital({ ...newVital, type: e.target.value })}>
                  <option>Blood Pressure</option><option>Blood Glucose</option><option>Weight</option><option>Heart Rate</option>
                </select>
                <input type="text" aria-label="Vital reading value" placeholder={VITAL_HINTS[newVital.type] || 'Enter reading'} value={newVital.value} onChange={(e) => setNewVital({ ...newVital, value: e.target.value })} required />
                <button className="btn" type="submit">Log Reading</button>
              </form>
            </div>
            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Recent Vital Readings</h2>
              <div className="list">
                {vitals.length > 0 ? vitals.map((v) => (
                  <div key={v.id} className="row">
                    <div><strong>{v.vitalType}</strong>: {v.vitalValue}</div>
                    <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}><span className="meta">{v.logDate}</span><button type="button" className="btn danger-outline small" onClick={() => handleDeleteVital(v.id)}>Remove</button></div>
                  </div>
                )) : <p className="small">No vital signs logged yet.</p>}
              </div>
            </div>
          </div>
        )}

        {activeTab === 'caregiver' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '10px' }}>Registered Caregiver / Guardian Contact</h2>
              <form onSubmit={handleSaveCaregiver} style={{ display: 'flex', flexDirection: 'column', gap: '10px', maxWidth: '460px' }}>
                <label className="small">Caregiver Name<input type="text" required value={caregiver.name || ''} onChange={(e) => setCaregiver({ ...caregiver, name: e.target.value })} style={{ width: '100%', marginTop: '4px' }} /></label>
                <label className="small">Phone Number<input type="tel" value={caregiver.phone || ''} onChange={(e) => setCaregiver({ ...caregiver, phone: e.target.value })} style={{ width: '100%', marginTop: '4px' }} /></label>
                <label className="small">Email Address<input type="email" value={caregiver.email || ''} onChange={(e) => setCaregiver({ ...caregiver, email: e.target.value })} style={{ width: '100%', marginTop: '4px' }} /></label>
                <label className="small" style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                  <input type="checkbox" checked={Boolean(caregiver.notifyOnMissedDose)} onChange={(e) => setCaregiver({ ...caregiver, notifyOnMissedDose: e.target.checked })} />
                  I consent to sending caregiver alerts for missed doses (required before alerts can trigger)
                </label>
                <button className="btn" type="submit" style={{ alignSelf: 'flex-start', marginTop: '4px' }}>Save Caregiver Settings</button>
              </form>
            </div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px' }}>
                <h2 style={{ fontSize: '15px', margin: 0 }}>Caregiver Alert Dispatcher</h2>
                <span className="tag warn">Default Mode: Simulated (No SMS/Email Sent)</span>
              </div>
              <p className="small" style={{ margin: '8px 0 14px' }}>This build uses a local console simulator by default. Triggered alerts are audited below with their exact delivery status (<code>SIMULATED</code> vs <code>DELIVERED</code> vs <code>FAILED</code>).</p>
              <button type="button" className="btn secondary" onClick={handleSendTestAlert}>Trigger Test Caregiver Alert (Simulated)</button>
              {caregiverMsg && <div className={`alert ${caregiverMsg.type}`} role="status" style={{ marginTop: '12px', marginBottom: 0 }}><p style={{ color: 'var(--text)' }}>{caregiverMsg.text}</p></div>}
            </div>
            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '10px' }}>Caregiver Alert Audit Log</h2>
              {caregiverAlerts.length > 0 ? (
                <div className="table-scroll">
                  <table>
                    <thead><tr><th>Date</th><th>Caregiver</th><th>Type</th><th>Status</th><th>Provider</th></tr></thead>
                    <tbody>
                      {caregiverAlerts.map((log) => (
                        <tr key={log.id}>
                          <td>{log.createdAt ? new Date(log.createdAt).toLocaleString() : '—'}</td>
                          <td>{log.caregiverName || '—'}</td><td>{log.alertType}</td>
                          <td><span className={`tag ${log.deliveryStatus === 'DELIVERED' ? '' : log.deliveryStatus === 'FAILED' ? 'danger' : 'warn'}`}>{log.deliveryStatus}{log.simulated ? ' (Simulated)' : ''}</span></td>
                          <td className="small">{log.provider}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : <p className="small">No caregiver alerts recorded yet.</p>}
            </div>
          </div>
        )}

        {activeTab === 'profile' && (
          <div className="card" style={{ maxWidth: '540px' }}>
            <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Personal Health Profile</h2>
            <form onSubmit={handleSaveProfile} style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
              <label className="small">Age<input type="number" min={0} max={150} value={profile.age ?? ''} onChange={(e) => setProfile({ ...profile, age: e.target.value })} style={{ width: '100%', marginTop: '4px' }} /></label>
              <label className="small">Gender<select value={profile.gender || ''} onChange={(e) => setProfile({ ...profile, gender: e.target.value })} style={{ width: '100%', marginTop: '4px' }}><option value="">Select Gender</option><option>Female</option><option>Male</option><option>Other</option></select></label>
              <label className="small">Date of Birth<input type="date" value={profile.dateOfBirth || ''} onChange={(e) => setProfile({ ...profile, dateOfBirth: e.target.value })} style={{ width: '100%', marginTop: '4px' }} /></label>
              <label className="small">Phone<input type="tel" value={profile.phone || ''} onChange={(e) => setProfile({ ...profile, phone: e.target.value })} style={{ width: '100%', marginTop: '4px' }} /></label>
              <label className="small">Address<textarea value={profile.address || ''} onChange={(e) => setProfile({ ...profile, address: e.target.value })} style={{ width: '100%', marginTop: '4px' }} /></label>
              <label className="small">Emergency Contact<input type="text" value={profile.emergencyContact || ''} onChange={(e) => setProfile({ ...profile, emergencyContact: e.target.value })} style={{ width: '100%', marginTop: '4px' }} /></label>
              <label className="small">Profile Image URL (https:// or http://)<input type="url" placeholder="https://..." value={profile.profileImageUrl || ''} onChange={(e) => setProfile({ ...profile, profileImageUrl: e.target.value })} style={{ width: '100%', marginTop: '4px' }} /></label>
              {isSafeHttpUrl(profile.profileImageUrl) && <div><img src={profile.profileImageUrl} alt="Patient profile" style={{ maxWidth: '100px', borderRadius: '50%' }} /></div>}
              <label className="small">Blood Group<select value={profile.bloodType || ''} onChange={(e) => setProfile({ ...profile, bloodType: e.target.value })} style={{ width: '100%', marginTop: '4px' }}><option value="">Select Blood Group</option><option>A+</option><option>A-</option><option>B+</option><option>B-</option><option>AB+</option><option>AB-</option><option>O+</option><option>O-</option></select></label>
              <label className="small">Known Drug Allergies (comma separated)<input type="text" placeholder="e.g. Penicillin, Sulfa drugs" value={profile.allergies || ''} onChange={(e) => setProfile({ ...profile, allergies: e.target.value })} style={{ width: '100%', marginTop: '4px' }} /></label>
              <label className="small">Chronic Medical Conditions (comma separated)<input type="text" placeholder="e.g. Hypertension, Type 2 Diabetes" value={profile.conditions || ''} onChange={(e) => setProfile({ ...profile, conditions: e.target.value })} style={{ width: '100%', marginTop: '4px' }} /></label>
              <button className="btn" type="submit" style={{ alignSelf: 'flex-start', marginTop: '6px' }}>Save Profile</button>
              {profileSavedMsg && <div className={`alert ${profileSavedMsg.type}`} role="status" style={{ marginBottom: 0 }}><p style={{ color: 'var(--text)' }}>{profileSavedMsg.text}</p></div>}
            </form>
          </div>
        )}
      </main>
    </div>
  );
}
