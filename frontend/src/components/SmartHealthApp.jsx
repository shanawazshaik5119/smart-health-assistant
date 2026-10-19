import React, { useState, useEffect } from 'react';
import { useAuth } from '../context/AuthContext';
import { healthService } from '../services/api';
import {
  Home, Pill, Clock, AlertTriangle, MessageSquare,
  FileText, Calendar, Heart, ShieldAlert, User,
  Moon, Sun, LogOut, CheckCircle, Trash2, Send
} from 'lucide-react';

const NAV_ITEMS = [
  { id: 'dashboard', icon: <Home size={18} />, label: 'Dashboard' },
  { id: 'medications', icon: <Pill size={18} />, label: 'Medications' },
  { id: 'reminders', icon: <Clock size={18} />, label: 'Reminders' },
  { id: 'safety', icon: <AlertTriangle size={18} />, label: 'Safety Alerts' },
  { id: 'assistant', icon: <MessageSquare size={18} />, label: 'Ask AI' },
  { id: 'records', icon: <FileText size={18} />, label: 'Records' },
  { id: 'appointments', icon: <Calendar size={18} />, label: 'Appointments' },
  { id: 'vitals', icon: <Heart size={18} />, label: 'Health Monitoring' },
  { id: 'caregiver', icon: <ShieldAlert size={18} />, label: 'Caregiver Alerts' },
  { id: 'profile', icon: <User size={18} />, label: 'Profile' },
];

export default function SmartHealthApp() {
  const { user, logout } = useAuth();
  const [activeTab, setActiveTab] = useState('dashboard');
  const [isDark, setIsDark] = useState(false);

  // Core State
  const [profile, setProfile] = useState({});
  const [medications, setMedications] = useState([]);
  const [scheduleData, setScheduleData] = useState({ totalDoses: 0, takenDoses: 0, adherencePercentage: 0, schedule: [] });
  const [safetyAlerts, setSafetyAlerts] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [records, setRecords] = useState([]);
  const [vitals, setVitals] = useState([]);
  const [caregiver, setCaregiver] = useState({});
  const [chatMessages, setChatMessages] = useState([
    { role: 'ai', text: "Hello! I am your AI Medical Assistant grounded in verified clinical knowledge. Ask me about a medication, side effect, or health concern." }
  ]);
  const [chatInput, setChatInput] = useState('');
  const [chatLoading, setChatLoading] = useState(false);

  // Forms State
  const [newMed, setNewMed] = useState({ name: '', dosage: '', frequency: 'Once daily', timeSchedule: '08:00', foodInstructions: 'After meals', expiryDate: '' });
  const [newAppt, setNewAppt] = useState({ doctorName: '', appointmentDate: '', appointmentTime: '', notes: '' });
  const [newRecord, setNewRecord] = useState({ title: '', content: '' });
  const [recordQuery, setRecordQuery] = useState('');
  const [classifiedIntent, setClassifiedIntent] = useState('');
  const [newVital, setNewVital] = useState({ type: 'Blood Pressure', value: '' });
  const [caregiverMsg, setCaregiverMsg] = useState('');
  const [profileSavedMsg, setProfileSavedMsg] = useState('');

  // Load all user data on mount
  const refreshAllData = async () => {
    try {
      const [prof, meds, sched, alerts, appts, recs, vits, cg] = await Promise.all([
        healthService.getProfile(),
        healthService.getMedications(),
        healthService.getTodaySchedule(),
        healthService.getSafetyAlerts(),
        healthService.getAppointments(),
        healthService.getRecords(),
        healthService.getVitals(),
        healthService.getCaregiver(),
      ]);

      setProfile(prof || {});
      setMedications(meds || []);
      setScheduleData(sched || { totalDoses: 0, takenDoses: 0, adherencePercentage: 0, schedule: [] });
      setSafetyAlerts(alerts || []);
      setAppointments(appts || []);
      setRecords(recs || []);
      setVitals(vits || []);
      setCaregiver(cg || {});
    } catch (e) {
      console.warn('Error loading health data:', e);
    }
  };

  useEffect(() => {
    refreshAllData();
  }, []);

  const toggleTheme = () => {
    const next = !isDark;
    setIsDark(next);
    document.documentElement.setAttribute('data-theme', next ? 'dark' : 'light');
  };

  // --- Handlers ---
  const handleAddMed = async (e) => {
    e.preventDefault();
    if (!newMed.name || !newMed.dosage) return;
    await healthService.addMedication(newMed);
    setNewMed({ name: '', dosage: '', frequency: 'Once daily', timeSchedule: '08:00', foodInstructions: 'After meals', expiryDate: '' });
    refreshAllData();
  };

  const handleDeleteMed = async (id) => {
    if (window.confirm('Remove this medication from your schedule?')) {
      await healthService.deleteMedication(id);
      refreshAllData();
    }
  };

  const handleToggleDose = async (medId, doseIndex) => {
    await healthService.toggleDose(medId, doseIndex);
    refreshAllData();
  };

  const handleAddAppt = async (e) => {
    e.preventDefault();
    if (!newAppt.doctorName || !newAppt.appointmentDate || !newAppt.appointmentTime) return;
    await healthService.addAppointment(newAppt);
    setNewAppt({ doctorName: '', appointmentDate: '', appointmentTime: '', notes: '' });
    refreshAllData();
  };

  const handleDeleteAppt = async (id) => {
    await healthService.deleteAppointment(id);
    refreshAllData();
  };

  const handleAddRecord = async (e) => {
    e.preventDefault();
    if (!newRecord.title) return;
    await healthService.addRecord(newRecord.title, newRecord.content);
    setNewRecord({ title: '', content: '' });
    refreshAllData();
  };

  const handleDeleteRecord = async (id) => {
    await healthService.deleteRecord(id);
    refreshAllData();
  };

  const handleSearchRecords = async (e) => {
    e.preventDefault();
    const res = await healthService.searchRecords(recordQuery);
    setClassifiedIntent(res.intent);
    setRecords(res.records || []);
  };

  const handleAddVital = async (e) => {
    e.preventDefault();
    if (!newVital.value) return;
    await healthService.addVital(newVital.type, newVital.value);
    setNewVital({ type: 'Blood Pressure', value: '' });
    refreshAllData();
  };

  const handleSaveCaregiver = async (e) => {
    e.preventDefault();
    await healthService.saveCaregiver(caregiver);
    setCaregiverMsg('Caregiver contact updated in MySQL database.');
    setTimeout(() => setCaregiverMsg(''), 3000);
    refreshAllData();
  };

  const handleSendTestAlert = async () => {
    const res = await healthService.sendCaregiverAlert('Missed Dose Alert');
    setCaregiverMsg(res.message);
  };

  const handleSaveProfile = async (e) => {
    e.preventDefault();
    await healthService.saveProfile(profile);
    setProfileSavedMsg('✅ Profile successfully saved to database.');
    setTimeout(() => setProfileSavedMsg(''), 3000);
    refreshAllData();
  };

  const handleSendChat = async (e) => {
    e.preventDefault();
    if (!chatInput.trim() || chatLoading) return;
    const q = chatInput.trim();
    setChatInput('');
    setChatMessages((prev) => [...prev, { role: 'user', text: q }]);
    setChatLoading(true);

    try {
      const res = await healthService.askAi(q);
      setChatMessages((prev) => [
        ...prev,
        {
          role: 'ai',
          text: res.answer,
          citations: res.citations || [],
          latencyMs: res.latencyMs,
        },
      ]);
    } catch (err) {
      setChatMessages((prev) => [...prev, { role: 'ai', text: 'Sorry, could not connect to medical knowledge base.' }]);
    } finally {
      setChatLoading(false);
    }
  };

  return (
    <div style={{ display: 'flex', minHeight: '100vh', background: 'var(--bg)', color: 'var(--text)' }}>
      {/* Sidebar Navigation */}
      <nav style={{
        width: '240px',
        flexShrink: 0,
        background: 'var(--card)',
        borderRight: '1px solid var(--border)',
        padding: '20px 12px',
        display: 'flex',
        flexDirection: 'column',
        gap: '4px',
      }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '8px', padding: '8px 12px 20px', fontWeight: 'bold', color: 'var(--brand)', fontSize: '16px' }}>
          <span style={{ width: '10px', height: '10px', borderRadius: '50%', background: 'var(--brand)', display: 'inline-block' }}></span>
          Smart Health <span style={{ fontSize: '11px', background: 'var(--ok-bg)', color: 'var(--brand-dark)', padding: '2px 6px', borderRadius: '4px' }}>SHC</span>
        </div>

        {NAV_ITEMS.map((item) => {
          const isActive = activeTab === item.id;
          return (
            <div
              key={item.id}
              onClick={() => setActiveTab(item.id)}
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: '10px',
                padding: '10px 14px',
                borderRadius: '8px',
                cursor: 'pointer',
                fontSize: '13px',
                fontWeight: isActive ? 600 : 500,
                background: isActive ? 'var(--brand)' : 'transparent',
                color: isActive ? '#fff' : 'var(--muted)',
                transition: 'all 0.15s',
              }}
            >
              <span style={{ width: '18px', textAlign: 'center' }}>{item.icon}</span>
              <span>{item.label}</span>
              {item.id === 'safety' && safetyAlerts.length > 0 && (
                <span style={{ marginLeft: 'auto', background: 'var(--danger)', color: '#fff', fontSize: '10px', padding: '2px 6px', borderRadius: '10px' }}>
                  {safetyAlerts.length}
                </span>
              )}
            </div>
          );
        })}

        <div style={{ marginTop: 'auto', paddingTop: '16px', borderTop: '1px solid var(--border)' }}>
          <div style={{ fontSize: '11px', color: 'var(--muted)', padding: '0 8px 10px' }}>
            Batch CSE-C13 · GPREC
          </div>
          <button
            onClick={logout}
            style={{
              width: '100%',
              display: 'flex',
              alignItems: 'center',
              gap: '8px',
              padding: '8px 12px',
              background: 'transparent',
              border: '1px solid var(--border)',
              borderRadius: '6px',
              color: 'var(--muted)',
              fontSize: '12px',
              cursor: 'pointer',
            }}
          >
            <LogOut size={14} />
            Sign Out
          </button>
        </div>
      </nav>

      {/* Main Content Area */}
      <main style={{ flex: 1, minWidth: 0, padding: '24px 32px', overflowX: 'auto' }}>
        {/* Topbar */}
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '20px', flexWrap: 'wrap', gap: '10px' }}>
          <div>
            <h1 style={{ fontSize: '20px', fontWeight: 700, margin: 0 }}>
              {NAV_ITEMS.find((n) => n.id === activeTab)?.label}
            </h1>
            <span style={{ fontSize: '12px', color: 'var(--muted)' }}>
              AI Based Smart Health Companion · Personal Medical Hub
            </span>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: '14px' }}>
            <button
              onClick={toggleTheme}
              className="btn secondary small"
              style={{ display: 'flex', alignItems: 'center', gap: '6px' }}
            >
              {isDark ? <Sun size={14} /> : <Moon size={14} />}
              {isDark ? 'Light' : 'Dark'}
            </button>

            <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
              <div style={{
                width: '32px',
                height: '32px',
                borderRadius: '50%',
                background: 'var(--brand)',
                color: '#fff',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                fontSize: '13px',
                fontWeight: 'bold',
              }}>
                {(user?.fullName || user?.username || 'U').charAt(0).toUpperCase()}
              </div>
              <div style={{ fontSize: '13px', lineHeight: '1.2' }}>
                <div style={{ fontWeight: 600 }}>{user?.fullName || user?.username}</div>
                <div style={{ fontSize: '11px', color: 'var(--muted)' }}>{user?.email}</div>
              </div>
            </div>
          </div>
        </div>

        {/* --- 1. DASHBOARD --- */}
        {activeTab === 'dashboard' && (
          <div>
            <div className="grid">
              <div className="card stat">
                <div className="num" style={{ color: 'var(--brand)' }}>{scheduleData.totalDoses}</div>
                <div className="lbl">Doses due today</div>
              </div>
              <div className="card stat">
                <div className="num" style={{ color: 'var(--accent)' }}>
                  {scheduleData.totalDoses > 0 ? `${scheduleData.adherencePercentage}%` : '—'}
                </div>
                <div className="lbl">Today's Adherence</div>
              </div>
              <div className="card stat">
                <div className="num" style={{ color: safetyAlerts.length > 0 ? 'var(--danger)' : 'var(--muted)' }}>
                  {safetyAlerts.length}
                </div>
                <div className="lbl">Active safety alerts</div>
              </div>
              <div className="card stat">
                <div className="num" style={{ color: 'var(--brand-dark)' }}>{appointments.length}</div>
                <div className="lbl">Upcoming appointments</div>
              </div>
            </div>

            <div className="card" style={{ marginBottom: '16px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
                <h2 style={{ fontSize: '15px', margin: 0 }}>Today's Medication Schedule</h2>
                <span className="small">{new Date().toLocaleDateString('en-US', { weekday: 'long', month: 'short', day: 'numeric' })}</span>
              </div>
              <div className="list">
                {scheduleData.schedule.length > 0 ? (
                  scheduleData.schedule.map((item) => (
                    <div key={item.id} className="row">
                      <div>
                        <strong>{item.name}</strong>{' '}
                        <span className="meta">
                          {item.dosage} · {item.time} · {item.foodInstructions}
                        </span>
                      </div>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                        <span className={`tag ${item.allTaken ? '' : 'warn'}`}>
                          {item.allTaken ? 'Taken' : 'Pending'}
                        </span>
                      </div>
                    </div>
                  ))
                ) : (
                  <p className="small">No medications scheduled for today. Add medications under the Medications tab.</p>
                )}
              </div>
            </div>

            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Recent Safety & Interaction Alerts</h2>
              {safetyAlerts.length > 0 ? (
                safetyAlerts.slice(0, 3).map((a, i) => (
                  <div key={i} className={`alert ${a.level}`}>
                    <h3>
                      {a.title} <span className={`tag ${a.level}`}>{a.severity}</span>
                    </h3>
                    <p>{a.note}</p>
                  </div>
                ))
              ) : (
                <p className="small">No active contraindications or interaction alerts detected with your current medicines.</p>
              )}
            </div>
          </div>
        )}

        {/* --- 2. MEDICATIONS --- */}
        {activeTab === 'medications' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Add Medication to Schedule</h2>
              <form onSubmit={handleAddMed} className="inline" style={{ display: 'flex', gap: '10px', flexWrap: 'wrap' }}>
                <input
                  type="text"
                  placeholder="Medicine name (e.g. Metformin)"
                  value={newMed.name}
                  onChange={(e) => setNewMed({ ...newMed, name: e.target.value })}
                  required
                />
                <input
                  type="text"
                  placeholder="Dosage (e.g. 500mg)"
                  value={newMed.dosage}
                  onChange={(e) => setNewMed({ ...newMed, dosage: e.target.value })}
                  required
                />
                <select
                  value={newMed.frequency}
                  onChange={(e) => setNewMed({ ...newMed, frequency: e.target.value })}
                >
                  <option>Once daily</option>
                  <option>Twice daily</option>
                  <option>Three times daily</option>
                  <option>As needed</option>
                </select>
                <input
                  type="time"
                  value={newMed.timeSchedule}
                  onChange={(e) => setNewMed({ ...newMed, timeSchedule: e.target.value })}
                />
                <input
                  type="date"
                  placeholder="Expiry date"
                  value={newMed.expiryDate}
                  onChange={(e) => setNewMed({ ...newMed, expiryDate: e.target.value })}
                />
                <button className="btn" type="submit">Add Medication</button>
              </form>
            </div>

            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Current Medication Routine</h2>
              <div style={{ overflowX: 'auto' }}>
                <table>
                  <thead>
                    <tr>
                      <th>Name</th>
                      <th>Dosage</th>
                      <th>Frequency</th>
                      <th>Time</th>
                      <th>Expiry</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {medications.length > 0 ? (
                      medications.map((m) => (
                        <tr key={m.id}>
                          <td><strong>{m.name}</strong></td>
                          <td>{m.dosage}</td>
                          <td>{m.frequency}</td>
                          <td>{m.timeSchedule}</td>
                          <td>{m.expiryDate || 'N/A'}</td>
                          <td>
                            <button
                              className="btn secondary small"
                              onClick={() => handleDeleteMed(m.id)}
                            >
                              Remove
                            </button>
                          </td>
                        </tr>
                      ))
                    ) : (
                      <tr>
                        <td colSpan={6} className="small" style={{ textAlign: 'center', padding: '20px' }}>
                          No medications registered yet.
                        </td>
                      </tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        )}

        {/* --- 3. REMINDERS & ADHERENCE --- */}
        {activeTab === 'reminders' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px' }}>Adherence Tracker</h2>
              <div className="progressbar" style={{ margin: '10px 0' }}>
                <div style={{ width: `${scheduleData.adherencePercentage}%` }}></div>
              </div>
              <p className="small">
                {scheduleData.totalDoses > 0
                  ? `${scheduleData.takenDoses} of ${scheduleData.totalDoses} doses recorded today (${scheduleData.adherencePercentage}%)`
                  : 'Add medications to start tracking daily adherence.'}
              </p>
            </div>

            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Mark Today's Doses</h2>
              <div className="list">
                {scheduleData.schedule.length > 0 ? (
                  scheduleData.schedule.map((m) => (
                    <div key={m.id}>
                      {m.doses.map((taken, idx) => (
                        <div key={idx} className="row" style={{ marginBottom: '8px' }}>
                          <div>
                            <strong>{m.name}</strong>{' '}
                            <span className="meta">
                              {m.dosage} · {m.time} {m.doses.length > 1 ? `· Dose ${idx + 1} of ${m.doses.length}` : ''}
                            </span>
                          </div>
                          <button
                            className={`btn ${taken ? 'secondary' : ''} small`}
                            onClick={() => handleToggleDose(m.id, idx)}
                          >
                            {taken ? '✓ Taken (Undo)' : 'Mark Taken'}
                          </button>
                        </div>
                      ))}
                    </div>
                  ))
                ) : (
                  <p className="small">No medications configured.</p>
                )}
              </div>
            </div>
          </div>
        )}

        {/* --- 4. SAFETY ALERTS --- */}
        {activeTab === 'safety' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px' }}>Rule-Based Medication Safety Engine</h2>
              <p className="small">
                The safety engine cross-checks all prescribed medications against your recorded allergies, chronic conditions, duplicate entries, and expiry dates to prevent adverse drug events (ADEs).
              </p>
            </div>

            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Active Safety & Interaction Alerts</h2>
              {safetyAlerts.length > 0 ? (
                safetyAlerts.map((a, i) => (
                  <div key={i} className={`alert ${a.level}`}>
                    <h3>
                      {a.title} <span className={`tag ${a.level}`}>{a.severity}</span>
                    </h3>
                    <p>{a.note}</p>
                  </div>
                ))
              ) : (
                <div style={{ padding: '20px', textAlign: 'center' }}>
                  <CheckCircle size={32} color="var(--brand)" style={{ margin: '0 auto 8px' }} />
                  <p className="small">All clear! No interactions or contraindications found in your current profile.</p>
                </div>
              )}
            </div>
          </div>
        )}

        {/* --- 5. ASK AI (RAG MEDICAL ASSISTANT) --- */}
        {activeTab === 'assistant' && (
          <div className="card">
            <h2 style={{ fontSize: '15px' }}>Medical Information & Medicine Explainer</h2>
            <p className="small" style={{ marginBottom: '14px' }}>
              Answers are generated using Retrieval-Augmented Generation (RAG) backed by our verified medical knowledge vector store (384-dimensional embeddings).
            </p>

            <div style={{
              background: 'var(--card)',
              border: '1px solid var(--border)',
              borderRadius: '10px',
              padding: '16px',
              height: '380px',
              overflowY: 'auto',
              display: 'flex',
              flexDirection: 'column',
              gap: '12px',
            }}>
              {chatMessages.map((m, i) => {
                const isUser = m.role === 'user';
                return (
                  <div
                    key={i}
                    style={{
                      maxWidth: '85%',
                      alignSelf: isUser ? 'flex-end' : 'flex-start',
                      background: isUser ? 'var(--brand)' : 'var(--ok-bg)',
                      color: isUser ? '#fff' : 'var(--text)',
                      padding: '10px 14px',
                      borderRadius: '10px',
                      fontSize: '13px',
                      lineHeight: '1.5',
                      whiteSpace: 'pre-wrap',
                    }}
                  >
                    {m.text}
                    {m.citations && m.citations.length > 0 && (
                      <div style={{
                        marginTop: '8px',
                        paddingTop: '8px',
                        borderTop: '1px solid rgba(0,0,0,0.1)',
                        fontSize: '11px',
                        opacity: 0.9,
                      }}>
                        <strong>Grounded Citations:</strong>
                        {m.citations.map((c, ci) => (
                          <div key={ci}>• {c.topic} — {c.source} ({c.similarity}% Match)</div>
                        ))}
                      </div>
                    )}
                  </div>
                );
              })}
              {chatLoading && (
                <div style={{ alignSelf: 'flex-start', background: 'var(--ok-bg)', padding: '8px 12px', borderRadius: '8px', fontSize: '12px' }}>
                  Searching medical vector embeddings...
                </div>
              )}
            </div>

            <form onSubmit={handleSendChat} style={{ display: 'flex', gap: '8px', marginTop: '12px' }}>
              <input
                type="text"
                placeholder="e.g. What is metformin used for? Or what happens if I take warfarin with aspirin?"
                value={chatInput}
                onChange={(e) => setChatInput(e.target.value)}
                style={{ flex: 1 }}
              />
              <button className="btn" type="submit" disabled={chatLoading}>
                <Send size={14} style={{ marginRight: '4px' }} />
                Ask AI
              </button>
            </form>
          </div>
        )}

        {/* --- 6. RECORDS & SUMMARIZATION --- */}
        {activeTab === 'records' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px' }}>Upload & Summarize Medical Report</h2>
              <form onSubmit={handleAddRecord} style={{ display: 'flex', flexDirection: 'column', gap: '10px', marginTop: '10px' }}>
                <input
                  type="text"
                  placeholder="Document Title (e.g. Complete Blood Count - Oct 2026)"
                  value={newRecord.title}
                  onChange={(e) => setNewRecord({ ...newRecord, title: e.target.value })}
                  required
                />
                <textarea
                  placeholder="Report text or notes to summarize..."
                  value={newRecord.content}
                  onChange={(e) => setNewRecord({ ...newRecord, content: e.target.value })}
                />
                <button className="btn" type="submit" style={{ alignSelf: 'flex-start' }}>
                  Summarize & Save
                </button>
              </form>
            </div>

            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px' }}>Natural Language Record Search (Intent Classification)</h2>
              <form onSubmit={handleSearchRecords} style={{ display: 'flex', gap: '8px', margin: '10px 0' }}>
                <input
                  type="text"
                  placeholder="e.g. show my last blood test, or check prescription..."
                  value={recordQuery}
                  onChange={(e) => setRecordQuery(e.target.value)}
                  style={{ flex: 1 }}
                />
                <button className="btn secondary" type="submit">Search</button>
              </form>
              {classifiedIntent && (
                <p className="small" style={{ color: 'var(--brand)' }}>
                  Classified Query Intent: <strong>{classifiedIntent}</strong>
                </p>
              )}
            </div>

            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Saved Medical Records</h2>
              <div className="list">
                {records.length > 0 ? (
                  records.map((r) => (
                    <div key={r.id} className="row" style={{ flexDirection: 'column', alignItems: 'flex-start' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', width: '100%' }}>
                        <strong>{r.title}</strong>
                        <button className="btn secondary small" onClick={() => handleDeleteRecord(r.id)}>
                          Remove
                        </button>
                      </div>
                      <p className="small" style={{ margin: '6px 0 0' }}>{r.summary}</p>
                    </div>
                  ))
                ) : (
                  <p className="small">No medical records saved yet.</p>
                )}
              </div>
            </div>
          </div>
        )}

        {/* --- 7. APPOINTMENTS --- */}
        {activeTab === 'appointments' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '10px' }}>Schedule Doctor Appointment</h2>
              <form onSubmit={handleAddAppt} className="inline" style={{ display: 'flex', gap: '10px', flexWrap: 'wrap' }}>
                <input
                  type="text"
                  placeholder="Doctor Name (e.g. Dr. Rao)"
                  value={newAppt.doctorName}
                  onChange={(e) => setNewAppt({ ...newAppt, doctorName: e.target.value })}
                  required
                />
                <input
                  type="date"
                  value={newAppt.appointmentDate}
                  onChange={(e) => setNewAppt({ ...newAppt, appointmentDate: e.target.value })}
                  required
                />
                <input
                  type="time"
                  value={newAppt.appointmentTime}
                  onChange={(e) => setNewAppt({ ...newAppt, appointmentTime: e.target.value })}
                  required
                />
                <button className="btn" type="submit">Add Appointment</button>
              </form>
            </div>

            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Upcoming Appointments</h2>
              <div className="list">
                {appointments.length > 0 ? (
                  appointments.map((a) => (
                    <div key={a.id} className="row">
                      <div>
                        <strong>{a.doctorName}</strong>{' '}
                        <span className="meta">{a.appointmentDate} · {a.appointmentTime}</span>
                      </div>
                      <button className="btn secondary small" onClick={() => handleDeleteAppt(a.id)}>
                        Remove
                      </button>
                    </div>
                  ))
                ) : (
                  <p className="small">No upcoming appointments scheduled.</p>
                )}
              </div>
            </div>
          </div>
        )}

        {/* --- 8. VITALS MONITORING --- */}
        {activeTab === 'vitals' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '10px' }}>Log Vital Sign Reading</h2>
              <form onSubmit={handleAddVital} className="inline" style={{ display: 'flex', gap: '10px' }}>
                <select
                  value={newVital.type}
                  onChange={(e) => setNewVital({ ...newVital, type: e.target.value })}
                >
                  <option>Blood Pressure</option>
                  <option>Blood Glucose</option>
                  <option>Weight</option>
                  <option>Heart Rate</option>
                </select>
                <input
                  type="text"
                  placeholder="Value e.g. 120/80 or 95 mg/dL"
                  value={newVital.value}
                  onChange={(e) => setNewVital({ ...newVital, value: e.target.value })}
                  required
                />
                <button className="btn" type="submit">Log Reading</button>
              </form>
            </div>

            <div className="card">
              <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Recent Vital Readings</h2>
              <div className="list">
                {vitals.length > 0 ? (
                  vitals.map((v) => (
                    <div key={v.id} className="row">
                      <div>
                        <strong>{v.vitalType}</strong>: {v.vitalValue}
                      </div>
                      <span className="meta">{v.logDate}</span>
                    </div>
                  ))
                ) : (
                  <p className="small">No vital signs logged yet.</p>
                )}
              </div>
            </div>
          </div>
        )}

        {/* --- 9. CAREGIVER SUPPORT --- */}
        {activeTab === 'caregiver' && (
          <div>
            <div className="card" style={{ marginBottom: '16px' }}>
              <h2 style={{ fontSize: '15px', marginBottom: '10px' }}>Registered Caregiver / Guardian Contact</h2>
              <form onSubmit={handleSaveCaregiver} style={{ display: 'flex', flexDirection: 'column', gap: '10px', maxWidth: '420px' }}>
                <label className="small">
                  Caregiver Name
                  <input
                    type="text"
                    value={caregiver.name || ''}
                    onChange={(e) => setCaregiver({ ...caregiver, name: e.target.value })}
                    style={{ width: '100%', marginTop: '4px' }}
                  />
                </label>
                <label className="small">
                  Phone Number
                  <input
                    type="text"
                    value={caregiver.phone || ''}
                    onChange={(e) => setCaregiver({ ...caregiver, phone: e.target.value })}
                    style={{ width: '100%', marginTop: '4px' }}
                  />
                </label>
                <button className="btn" type="submit" style={{ alignSelf: 'flex-start', marginTop: '6px' }}>
                  Save Caregiver Contact
                </button>
              </form>
            </div>

            <div className="card">
              <h2 style={{ fontSize: '15px' }}>Automated Missed-Dose Alert Simulator</h2>
              <p className="small" style={{ margin: '8px 0 14px' }}>
                In this system, repeated missed doses or severe safety contraindications automatically dispatch an emergency alert to the caregiver.
              </p>
              <button className="btn secondary" onClick={handleSendTestAlert}>
                Trigger Test Caregiver Notification
              </button>
              {caregiverMsg && (
                <p className="small" style={{ marginTop: '12px', color: 'var(--brand)', fontWeight: 600 }}>
                  {caregiverMsg}
                </p>
              )}
            </div>
          </div>
        )}

        {/* --- 10. PROFILE --- */}
        {activeTab === 'profile' && (
          <div className="card" style={{ maxWidth: '520px' }}>
            <h2 style={{ fontSize: '15px', marginBottom: '12px' }}>Personal Health Profile</h2>
            <form onSubmit={handleSaveProfile} style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
              <label className="small">
  Age
  <input
    type="number"
    value={profile.age || ''}
    onChange={(e) => setProfile({ ...profile, age: e.target.value })}
    style={{ width: '100%', marginTop: '4px' }}
  />
</label>

<label className="small">
  Gender
  <select
    value={profile.gender || ''}
    onChange={(e) => setProfile({ ...profile, gender: e.target.value })}
    style={{ width: '100%', marginTop: '4px' }}
  >
    <option value="">Select Gender</option>
    <option>Female</option>
    <option>Male</option>
    <option>Other</option>
  </select>
</label>

<label className="small">
  Date of Birth
  <input
    type="date"
    value={profile.dateOfBirth || ''}
    onChange={(e) => setProfile({ ...profile, dateOfBirth: e.target.value })}
    style={{ width: '100%', marginTop: '4px' }}
  />
</label>

<label className="small">
  Phone
  <input
    type="tel"
    value={profile.phone || ''}
    onChange={(e) => setProfile({ ...profile, phone: e.target.value })}
    style={{ width: '100%', marginTop: '4px' }}
  />
</label>

<label className="small">
  Address
  <textarea
    value={profile.address || ''}
    onChange={(e) => setProfile({ ...profile, address: e.target.value })}
    style={{ width: '100%', marginTop: '4px' }}
  />
</label>

<label className="small">
  Emergency Contact
  <input
    type="text"
    value={profile.emergencyContact || ''}
    onChange={(e) => setProfile({ ...profile, emergencyContact: e.target.value })}
    style={{ width: '100%', marginTop: '4px' }}
  />
</label>

<label className="small">
  Profile Image URL
  <input
    type="url"
    placeholder="https://..."
    value={profile.profileImageUrl || ''}
    onChange={(e) => setProfile({ ...profile, profileImageUrl: e.target.value })}
    style={{ width: '100%', marginTop: '4px' }}
  />
</label>

{profile.profileImageUrl && (
  <div style={{ marginTop: '8px' }}>
    <img src={profile.profileImageUrl} alt="Profile" style={{ maxWidth: '120px', borderRadius: '50%' }} />
  </div>
)}

<label className="small">
  Blood Group
  <select
    value={profile.bloodType || ''}
    onChange={(e) => setProfile({ ...profile, bloodType: e.target.value })}
    style={{ width: '100%', marginTop: '4px' }}
  >
    <option value="">Select Blood Group</option>
    <option>A+</option><option>A-</option>
    <option>B+</option><option>B-</option>
    <option>AB+</option><option>AB-</option>
    <option>O+</option><option>O-</option>
  </select>
</label>

<label className="small">
  Known Drug Allergies (comma separated)
  <input
    type="text"
    placeholder="e.g. Penicillin, Sulfa drugs"
    value={profile.allergies || ''}
    onChange={(e) => setProfile({ ...profile, allergies: e.target.value })}
    style={{ width: '100%', marginTop: '4px' }}
  />
</label>

<label className="small">
  Chronic Medical Conditions (comma separated)
  <input
    type="text"
    placeholder="e.g. Hypertension, Type 2 Diabetes"
    value={profile.conditions || ''}
    onChange={(e) => setProfile({ ...profile, conditions: e.target.value })}
    style={{ width: '100%', marginTop: '4px' }}
  />
</label>

              <button className="btn" type="submit" style={{ alignSelf: 'flex-start', marginTop: '8px' }}>
                Save Profile
              </button>
              {profileSavedMsg && (
                <p className="small" style={{ color: 'var(--brand)', fontWeight: 600 }}>{profileSavedMsg}</p>
              )}
            </form>
          </div>
        )}
      </main>
    </div>
  );
}
