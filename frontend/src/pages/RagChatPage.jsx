import React, { useState, useEffect, useRef } from 'react';
import { ragService, documentService, extractApiError } from '../services/api';
import { Send, Bot, User, Sparkles, BookOpen, Clock, ChevronDown, ChevronUp, Layers, HelpCircle } from 'lucide-react';

const RagChatPage = () => {
  const [messages, setMessages] = useState([
    {
      sender: 'ASSISTANT',
      text: 'Hello! I am your Smart Health Companion RAG Assistant. Ask questions about your uploaded private documents. When no external LLM is configured, I return grounded source excerpts directly instead of fabricating answers.',
      citations: [],
      executionTimeMs: 0,
    },
  ]);
  const [inputQuery, setInputQuery] = useState('');
  const [documents, setDocuments] = useState([]);
  const [selectedDocId, setSelectedDocId] = useState('');
  const [topK, setTopK] = useState(4);
  const [loading, setLoading] = useState(false);
  const [expandedCitations, setExpandedCitations] = useState({});

  const messagesEndRef = useRef(null);

  useEffect(() => {
    const loadDocs = async () => {
      try {
        const data = await documentService.getDocuments();
        setDocuments(data);
      } catch (err) {
        console.error('Could not load documents for filter', err);
      }
    };
    loadDocs();
  }, []);

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, loading]);

  const toggleCitation = (msgIndex, citIndex) => {
    const key = `${msgIndex}-${citIndex}`;
    setExpandedCitations((prev) => ({ ...prev, [key]: !prev[key] }));
  };

  const handleSend = async (e) => {
    e.preventDefault();
    if (!inputQuery.trim() || loading) return;

    const userQuery = inputQuery.trim();
    setInputQuery('');

    // Add user message to state
    setMessages((prev) => [...prev, { sender: 'USER', text: userQuery }]);
    setLoading(true);

    try {
      const response = await ragService.queryRag({
        query: userQuery,
        topK: parseInt(topK, 10),
        documentId: selectedDocId ? parseInt(selectedDocId, 10) : null,
      });

      setMessages((prev) => [
        ...prev,
        {
          sender: 'ASSISTANT',
          text: response.answer,
          citations: response.citations || [],
          executionTimeMs: response.executionTimeMs || 0,
          embeddingMode: response.embeddingMode,
          generationMode: response.generationMode,
        },
      ]);
    } catch (err) {
      console.error('RAG Query Failed', err);
      setMessages((prev) => [
        ...prev,
        {
          sender: 'ASSISTANT',
          text: extractApiError(err, 'Unable to run RAG search. Ensure documents are uploaded and the backend is running.'),
          citations: [],
          executionTimeMs: 0,
        },
      ]);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ maxWidth: '1100px', margin: '0 auto', padding: '24px 20px', display: 'flex', flexDirection: 'column', height: 'calc(100vh - 84px)' }}>
      {/* Top Controls Bar */}
      <div className="glass-panel" style={{
        display: 'flex',
        flexWrap: 'wrap',
        alignItems: 'center',
        justifyContent: 'space-between',
        padding: '12px 20px',
        marginBottom: '16px',
        gap: '12px',
      }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
          <Sparkles size={20} color="#38bdf8" />
          <span style={{ fontSize: '0.95rem', fontWeight: 700 }}>RAG Contextual Assistant</span>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: '16px', flexWrap: 'wrap' }}>
          {/* Document Scope Filter */}
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
            <span style={{ fontSize: '0.8rem', color: '#94a3b8' }}>Knowledge Scope:</span>
            <select
              value={selectedDocId}
              onChange={(e) => setSelectedDocId(e.target.value)}
              style={{
                background: '#0f172a',
                border: '1px solid #334155',
                color: '#cbd5e1',
                padding: '6px 12px',
                borderRadius: '8px',
                fontSize: '0.85rem',
                outline: 'none',
              }}
            >
              <option value="">All Documents in Knowledge Base</option>
              {documents.map((doc) => (
                <option key={doc.id} value={doc.id}>
                  {doc.title} ({doc.totalChunks} chunks)
                </option>
              ))}
            </select>
          </div>

          {/* Top-K Selector */}
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
            <span style={{ fontSize: '0.8rem', color: '#94a3b8' }}>Vector Top-K:</span>
            <select
              value={topK}
              onChange={(e) => setTopK(e.target.value)}
              style={{
                background: '#0f172a',
                border: '1px solid #334155',
                color: '#cbd5e1',
                padding: '6px 12px',
                borderRadius: '8px',
                fontSize: '0.85rem',
                outline: 'none',
              }}
            >
              <option value={2}>Top 2 Chunks</option>
              <option value={4}>Top 4 Chunks (Default)</option>
              <option value={6}>Top 6 Chunks</option>
              <option value={8}>Top 8 Chunks</option>
            </select>
          </div>
        </div>
      </div>

      {/* Chat Messages Timeline */}
      <div className="glass-panel" style={{
        flex: 1,
        overflowY: 'auto',
        padding: '24px',
        display: 'flex',
        flexDirection: 'column',
        gap: '20px',
        marginBottom: '16px',
      }}>
        {messages.map((msg, index) => {
          const isUser = msg.sender === 'USER';
          return (
            <div
              key={index}
              style={{
                display: 'flex',
                gap: '14px',
                alignSelf: isUser ? 'flex-end' : 'flex-start',
                maxWidth: isUser ? '80%' : '85%',
              }}
            >
              {!isUser && (
                <div style={{
                  width: '36px',
                  height: '36px',
                  borderRadius: '10px',
                  background: 'linear-gradient(135deg, #06b6d4, #4f46e5)',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  color: '#fff',
                  flexShrink: 0,
                  marginTop: '4px',
                }}>
                  <Bot size={20} />
                </div>
              )}

              <div style={{
                display: 'flex',
                flexDirection: 'column',
                alignItems: isUser ? 'flex-end' : 'flex-start',
              }}>
                <div style={{
                  padding: '14px 18px',
                  borderRadius: isUser ? '16px 16px 2px 16px' : '16px 16px 16px 2px',
                  background: isUser ? '#4f46e5' : '#1e293b',
                  color: '#f8fafc',
                  fontSize: '0.95rem',
                  lineHeight: '1.6',
                  border: isUser ? 'none' : '1px solid #334155',
                  boxShadow: '0 4px 12px rgba(0, 0, 0, 0.2)',
                  whiteSpace: 'pre-wrap',
                }}>
                  {msg.text}
                </div>

                {/* Citations Card (if available for assistant response) */}
                {!isUser && msg.citations && msg.citations.length > 0 && (
                  <div style={{
                    marginTop: '12px',
                    width: '100%',
                    background: 'rgba(15, 23, 42, 0.6)',
                    border: '1px solid rgba(56, 189, 248, 0.2)',
                    borderRadius: '12px',
                    padding: '12px 16px',
                  }}>
                    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '8px' }}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '6px', fontSize: '0.8rem', color: '#38bdf8', fontWeight: 700 }}>
                        <BookOpen size={14} />
                        <span>Retrieved Citations & Source Chunks ({msg.citations.length})</span>
                      </div>
                      {msg.executionTimeMs > 0 && (
                        <div style={{ display: 'flex', alignItems: 'center', gap: '4px', fontSize: '0.75rem', color: '#94a3b8' }}>
                          <Clock size={12} />
                          <span>{msg.executionTimeMs} ms</span>
                        </div>
                      )}
                    </div>

                    <div style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
                      {msg.citations.map((cit, cIdx) => {
                        const isExpanded = expandedCitations[`${index}-${cIdx}`];
                        return (
                          <div
                            key={cIdx}
                            style={{
                              background: '#1e293b',
                              border: '1px solid #334155',
                              borderRadius: '8px',
                              padding: '8px 12px',
                              fontSize: '0.8rem',
                            }}
                          >
                            <div
                              onClick={() => toggleCitation(index, cIdx)}
                              style={{
                                display: 'flex',
                                alignItems: 'center',
                                justifyContent: 'space-between',
                                cursor: 'pointer',
                              }}
                            >
                              <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                                <span style={{
                                  background: 'rgba(79, 70, 229, 0.2)',
                                  color: '#a5b4fc',
                                  padding: '2px 6px',
                                  borderRadius: '4px',
                                  fontWeight: 700,
                                  fontSize: '0.75rem',
                                }}>
                                  Source {cIdx + 1}
                                </span>
                                <span style={{ fontWeight: 600, color: '#e2e8f0' }}>{cit.documentTitle}</span>
                                <span style={{ color: '#94a3b8' }}>[Chunk #{cit.chunkIndex + 1}]</span>
                              </div>

                              <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                                <span style={{
                                  color: '#34d399',
                                  fontWeight: 700,
                                  fontSize: '0.75rem',
                                }}>
                                  {(cit.similarityScore * 100).toFixed(1)}% match
                                </span>
                                {isExpanded ? <ChevronUp size={14} color="#94a3b8" /> : <ChevronDown size={14} color="#94a3b8" />}
                              </div>
                            </div>

                            {isExpanded && (
                              <div style={{
                                marginTop: '8px',
                                paddingTop: '8px',
                                borderTop: '1px solid #334155',
                                color: '#cbd5e1',
                                fontStyle: 'italic',
                                lineHeight: '1.4',
                              }}>
                                "{cit.snippet}"
                              </div>
                            )}
                          </div>
                        );
                      })}
                    </div>
                  </div>
                )}
              </div>

              {isUser && (
                <div style={{
                  width: '36px',
                  height: '36px',
                  borderRadius: '10px',
                  background: '#334155',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  color: '#cbd5e1',
                  flexShrink: 0,
                  marginTop: '4px',
                }}>
                  <User size={20} />
                </div>
              )}
            </div>
          );
        })}

        {loading && (
          <div style={{ display: 'flex', gap: '14px', alignSelf: 'flex-start', alignItems: 'center' }}>
            <div style={{
              width: '36px',
              height: '36px',
              borderRadius: '10px',
              background: 'linear-gradient(135deg, #06b6d4, #4f46e5)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: '#fff',
            }}>
              <Bot size={20} />
            </div>
            <div className="glass-panel" style={{
              padding: '12px 18px',
              borderRadius: '16px',
              color: '#94a3b8',
              fontSize: '0.85rem',
              display: 'flex',
              alignItems: 'center',
              gap: '8px',
            }}>
              <Layers size={16} className="animate-spin" />
              Searching vector space & computing similarity across knowledge chunks...
            </div>
          </div>
        )}

        <div ref={messagesEndRef} />
      </div>

      {/* Input Bar */}
      <form onSubmit={handleSend} style={{ display: 'flex', gap: '12px' }}>
        <input
          type="text"
          placeholder="Ask a question about your uploaded documents (e.g., 'What are the main findings in section 3?')..."
          value={inputQuery}
          onChange={(e) => setInputQuery(e.target.value)}
          disabled={loading}
          style={{
            flex: 1,
            background: 'rgba(30, 41, 59, 0.8)',
            border: '1px solid #334155',
            borderRadius: '12px',
            padding: '14px 20px',
            color: '#f8fafc',
            fontSize: '0.95rem',
            outline: 'none',
          }}
        />

        <button
          type="submit"
          disabled={loading || !inputQuery.trim()}
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: '8px',
            padding: '0 24px',
            borderRadius: '12px',
            background: 'linear-gradient(135deg, #4f46e5, #06b6d4)',
            color: '#fff',
            border: 'none',
            fontWeight: 700,
            fontSize: '0.95rem',
            opacity: loading || !inputQuery.trim() ? 0.6 : 1,
            boxShadow: '0 4px 14px rgba(79, 70, 229, 0.4)',
          }}
        >
          <Send size={18} />
          Send
        </button>
      </form>
    </div>
  );
};

export default RagChatPage;
