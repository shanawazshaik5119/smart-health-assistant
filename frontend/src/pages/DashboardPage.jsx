import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { documentService, extractApiError } from '../services/api';
import { UploadCloud, FileText, Trash2, Cpu, CheckCircle2, AlertCircle, Database, Layers, MessageSquareText } from 'lucide-react';

const DashboardPage = () => {
  const [documents, setDocuments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [selectedFile, setSelectedFile] = useState(null);
  const [customTitle, setCustomTitle] = useState('');
  const [statusMessage, setStatusMessage] = useState({ type: '', text: '' });

  const fetchDocuments = async () => {
    try {
      setLoading(true);
      const data = await documentService.getDocuments();
      setDocuments(data);
    } catch (err) {
      console.error('Failed to load documents', err);
      setStatusMessage({ type: 'error', text: extractApiError(err, 'Failed to load documents from database.') });
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchDocuments();
  }, []);

  const handleFileChange = (e) => {
    if (e.target.files && e.target.files[0]) {
      const file = e.target.files[0];
      setSelectedFile(file);
      if (!customTitle) {
        setCustomTitle(file.name.replace(/\.[^/.]+$/, ''));
      }
    }
  };

  const handleUpload = async (e) => {
    e.preventDefault();
    if (!selectedFile) {
      setStatusMessage({ type: 'error', text: 'Please choose a document to upload.' });
      return;
    }

    try {
      setUploading(true);
      setStatusMessage({ type: '', text: '' });

      const formData = new FormData();
      formData.append('file', selectedFile);
      if (customTitle.trim()) {
        formData.append('title', customTitle.trim());
      }

      await documentService.uploadDocument(formData);
      setStatusMessage({ type: 'success', text: `"${selectedFile.name}" successfully parsed, chunked, and vector-indexed!` });

      setSelectedFile(null);
      setCustomTitle('');
      // Reset input element
      const fileInput = document.getElementById('file-upload-input');
      if (fileInput) fileInput.value = '';

      fetchDocuments();
    } catch (err) {
      setStatusMessage({
        type: 'error',
        text: extractApiError(err, 'Document processing and vectorization failed.'),
      });
    } finally {
      setUploading(false);
    }
  };

  const handleDelete = async (id, title) => {
    if (!window.confirm(`Are you sure you want to delete "${title}" and its vector embeddings?`)) {
      return;
    }

    try {
      await documentService.deleteDocument(id);
      setStatusMessage({ type: 'success', text: `Document "${title}" removed from knowledge base.` });
      fetchDocuments();
    } catch (err) {
      setStatusMessage({ type: 'error', text: 'Failed to delete document.' });
    }
  };

  const totalChunks = documents.reduce((acc, doc) => acc + (doc.totalChunks || 0), 0);

  return (
    <div style={{ maxWidth: '1200px', margin: '0 auto', padding: '32px 24px' }}>
      {/* Header section */}
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: '32px' }}>
        <div>
          <h1 style={{ fontSize: '2rem', fontWeight: 800, letterSpacing: '-0.5px' }}>
            Knowledge Base & <span className="gradient-text">Vector Store</span>
          </h1>
          <p style={{ color: '#94a3b8', marginTop: '6px' }}>
            Ingest enterprise documents, generate vector embeddings, and power RAG contextual retrieval.
          </p>
        </div>

        <Link
          to="/chat"
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '8px',
            padding: '12px 20px',
            borderRadius: '10px',
            background: 'linear-gradient(135deg, #4f46e5, #06b6d4)',
            color: '#fff',
            fontWeight: 700,
            fontSize: '0.9rem',
            boxShadow: '0 4px 14px rgba(79, 70, 229, 0.4)',
          }}
        >
          <MessageSquareText size={18} />
          Launch RAG Assistant
        </Link>
      </div>

      {/* Metrics Row */}
      <div style={{
        display: 'grid',
        gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))',
        gap: '20px',
        marginBottom: '32px',
      }}>
        <div className="glass-panel" style={{ padding: '20px', display: 'flex', alignItems: 'center', gap: '16px' }}>
          <div style={{
            width: '48px',
            height: '48px',
            borderRadius: '12px',
            background: 'rgba(79, 70, 229, 0.15)',
            color: '#818cf8',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
          }}>
            <FileText size={24} />
          </div>
          <div>
            <div style={{ fontSize: '0.8rem', color: '#94a3b8', fontWeight: 600, textTransform: 'uppercase' }}>Ingested Documents</div>
            <div style={{ fontSize: '1.6rem', fontWeight: 800, color: '#f8fafc' }}>{documents.length}</div>
          </div>
        </div>

        <div className="glass-panel" style={{ padding: '20px', display: 'flex', alignItems: 'center', gap: '16px' }}>
          <div style={{
            width: '48px',
            height: '48px',
            borderRadius: '12px',
            background: 'rgba(6, 182, 212, 0.15)',
            color: '#38bdf8',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
          }}>
            <Layers size={24} />
          </div>
          <div>
            <div style={{ fontSize: '0.8rem', color: '#94a3b8', fontWeight: 600, textTransform: 'uppercase' }}>Vector Chunks Indexed</div>
            <div style={{ fontSize: '1.6rem', fontWeight: 800, color: '#f8fafc' }}>{totalChunks}</div>
          </div>
        </div>

        <div className="glass-panel" style={{ padding: '20px', display: 'flex', alignItems: 'center', gap: '16px' }}>
          <div style={{
            width: '48px',
            height: '48px',
            borderRadius: '12px',
            background: 'rgba(16, 185, 129, 0.15)',
            color: '#34d399',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
          }}>
            <Cpu size={24} />
          </div>
          <div>
            <div style={{ fontSize: '0.8rem', color: '#94a3b8', fontWeight: 600, textTransform: 'uppercase' }}>Embedding Dimension</div>
            <div style={{ fontSize: '1.6rem', fontWeight: 800, color: '#f8fafc' }}>384-d</div>
          </div>
        </div>

        <div className="glass-panel" style={{ padding: '20px', display: 'flex', alignItems: 'center', gap: '16px' }}>
          <div style={{
            width: '48px',
            height: '48px',
            borderRadius: '12px',
            background: 'rgba(245, 158, 11, 0.15)',
            color: '#fbbf24',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
          }}>
            <Database size={24} />
          </div>
          <div>
            <div style={{ fontSize: '0.8rem', color: 'var(--muted)', fontWeight: 600, textTransform: 'uppercase' }}>Vector Store</div>
            <div style={{ fontSize: '1.2rem', fontWeight: 800 }}>User-Scoped</div>
          </div>
        </div>
      </div>

      {/* Status Alert */}
      {statusMessage.text && (
        <div style={{
          display: 'flex',
          alignItems: 'center',
          gap: '12px',
          padding: '14px 20px',
          background: statusMessage.type === 'success' ? 'rgba(16, 185, 129, 0.12)' : 'rgba(239, 68, 68, 0.12)',
          border: `1px solid ${statusMessage.type === 'success' ? 'rgba(16, 185, 129, 0.3)' : 'rgba(239, 68, 68, 0.3)'}`,
          borderRadius: '12px',
          color: statusMessage.type === 'success' ? '#34d399' : '#f87171',
          marginBottom: '28px',
          fontSize: '0.9rem',
        }}>
          {statusMessage.type === 'success' ? <CheckCircle2 size={20} /> : <AlertCircle size={20} />}
          <span>{statusMessage.text}</span>
        </div>
      )}

      {/* Upload Box */}
      <div className="glass-panel" style={{ padding: '28px', marginBottom: '36px' }}>
        <h3 style={{ fontSize: '1.15rem', fontWeight: 700, marginBottom: '6px' }}>
          Add Document to Knowledge Base
        </h3>
        <p style={{ color: '#94a3b8', fontSize: '0.85rem', marginBottom: '20px' }}>
          Supported file formats: PDF (.pdf, text-based), Word (.docx), Plain Text (.txt), Markdown (.md). Documents are private to your account.
        </p>

        <form onSubmit={handleUpload} style={{ display: 'grid', gridTemplateColumns: '1fr 1fr auto', gap: '16px', alignItems: 'end' }}>
          <div>
            <label style={{ display: 'block', fontSize: '0.85rem', fontWeight: 600, color: '#cbd5e1', marginBottom: '6px' }}>
              Select Document File
            </label>
            <input
              id="file-upload-input"
              type="file"
              accept=".pdf,.txt,.md,.docx"
              onChange={handleFileChange}
              style={{
                width: '100%',
                background: '#0f172a',
                border: '1px solid #334155',
                borderRadius: '8px',
                padding: '10px 14px',
                color: '#cbd5e1',
                fontSize: '0.85rem',
              }}
            />
          </div>

          <div>
            <label style={{ display: 'block', fontSize: '0.85rem', fontWeight: 600, color: '#cbd5e1', marginBottom: '6px' }}>
              Document Title (Optional)
            </label>
            <input
              type="text"
              placeholder="e.g. FYP Project Requirements"
              value={customTitle}
              onChange={(e) => setCustomTitle(e.target.value)}
              style={{
                width: '100%',
                background: '#0f172a',
                border: '1px solid #334155',
                borderRadius: '8px',
                padding: '12px 14px',
                color: '#f8fafc',
                fontSize: '0.9rem',
                outline: 'none',
              }}
            />
          </div>

          <button
            type="submit"
            disabled={uploading || !selectedFile}
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '8px',
              padding: '12px 24px',
              borderRadius: '8px',
              background: '#4f46e5',
              color: '#ffffff',
              border: 'none',
              fontWeight: 700,
              fontSize: '0.9rem',
              opacity: uploading || !selectedFile ? 0.6 : 1,
              height: '46px',
            }}
          >
            <UploadCloud size={18} />
            {uploading ? 'Processing & Indexing...' : 'Upload & Embed'}
          </button>
        </form>
      </div>

      {/* Documents List Table */}
      <div className="glass-panel" style={{ overflow: 'hidden' }}>
        <div style={{ padding: '20px 24px', borderBottom: '1px solid rgba(255, 255, 255, 0.08)' }}>
          <h3 style={{ fontSize: '1.1rem', fontWeight: 700 }}>Indexed Document Repository</h3>
        </div>

        {loading ? (
          <div style={{ padding: '40px', textAlign: 'center', color: '#94a3b8' }}>
            Loading repository data from MySQL database...
          </div>
        ) : documents.length === 0 ? (
          <div style={{ padding: '48px 24px', textAlign: 'center' }}>
            <FileText size={42} color="#64748b" style={{ margin: '0 auto 12px' }} />
            <h4 style={{ fontSize: '1.05rem', fontWeight: 600, color: '#cbd5e1' }}>No documents uploaded yet</h4>
            <p style={{ color: '#94a3b8', fontSize: '0.85rem', marginTop: '4px' }}>
              Upload your research papers, notes, or project manuals above to get started.
            </p>
          </div>
        ) : (
          <div style={{ overflowX: 'auto' }}>
            <table style={{ width: '100%', borderCollapse: 'collapse', textAlign: 'left', fontSize: '0.9rem' }}>
              <thead>
                <tr style={{ background: 'rgba(15, 23, 42, 0.5)', borderBottom: '1px solid #334155', color: '#94a3b8' }}>
                  <th style={{ padding: '14px 20px', fontWeight: 600 }}>Title</th>
                  <th style={{ padding: '14px 20px', fontWeight: 600 }}>File Type</th>
                  <th style={{ padding: '14px 20px', fontWeight: 600 }}>File Size</th>
                  <th style={{ padding: '14px 20px', fontWeight: 600 }}>Chunks Indexed</th>
                  <th style={{ padding: '14px 20px', fontWeight: 600 }}>Status</th>
                  <th style={{ padding: '14px 20px', fontWeight: 600 }}>Date Added</th>
                  <th style={{ padding: '14px 20px', fontWeight: 600, textAlign: 'right' }}>Actions</th>
                </tr>
              </thead>
              <tbody>
                {documents.map((doc) => (
                  <tr key={doc.id} style={{ borderBottom: '1px solid rgba(255, 255, 255, 0.05)' }}>
                    <td style={{ padding: '16px 20px', fontWeight: 600, color: '#f8fafc' }}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                        <FileText size={18} color="#818cf8" />
                        <div>
                          <div>{doc.title}</div>
                          <div style={{ fontSize: '0.75rem', color: '#94a3b8' }}>{doc.originalFilename}</div>
                        </div>
                      </div>
                    </td>
                    <td style={{ padding: '16px 20px' }}>
                      <span style={{
                        padding: '4px 8px',
                        borderRadius: '6px',
                        fontSize: '0.75rem',
                        fontWeight: 700,
                        background: doc.fileType === 'pdf' ? 'rgba(239, 68, 68, 0.15)' : 'rgba(56, 189, 248, 0.15)',
                        color: doc.fileType === 'pdf' ? '#f87171' : '#38bdf8',
                        textTransform: 'uppercase',
                      }}>
                        {doc.fileType}
                      </span>
                    </td>
                    <td style={{ padding: '16px 20px', color: '#cbd5e1' }}>
                      {(doc.fileSize / 1024).toFixed(1)} KB
                    </td>
                    <td style={{ padding: '16px 20px', color: '#cbd5e1' }}>
                      <span style={{ fontWeight: 700, color: '#38bdf8' }}>{doc.totalChunks}</span> chunks
                    </td>
                    <td style={{ padding: '16px 20px' }}>
                      <span style={{
                        display: 'inline-flex',
                        alignItems: 'center',
                        gap: '6px',
                        fontSize: '0.8rem',
                        color: '#34d399',
                        fontWeight: 600,
                      }}>
                        <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#34d399' }}></span>
                        {doc.status}
                      </span>
                    </td>
                    <td style={{ padding: '16px 20px', color: '#94a3b8', fontSize: '0.85rem' }}>
                      {new Date(doc.createdAt).toLocaleDateString()}
                    </td>
                    <td style={{ padding: '16px 20px', textAlign: 'right' }}>
                      <button
                        onClick={() => handleDelete(doc.id, doc.title)}
                        title="Delete Document"
                        style={{
                          background: 'rgba(239, 68, 68, 0.1)',
                          border: 'none',
                          color: '#f87171',
                          padding: '6px 10px',
                          borderRadius: '6px',
                        }}
                      >
                        <Trash2 size={16} />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};

export default DashboardPage;
