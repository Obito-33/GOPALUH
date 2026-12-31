import React from 'react';
import { createRoot } from 'react-dom/client';
import './style.css';

type ChatItem = { role: 'user' | 'assistant'; content: string };
const API = 'http://127.0.0.1:8000';

function App() {
  const [text, setText] = React.useState('');
  const [busy, setBusy] = React.useState(false);
  const [recording, setRecording] = React.useState(false);
  const [items, setItems] = React.useState<ChatItem[]>([]);
  const [state, setState] = React.useState('Checking local assistant…');
  const [voiceStatus, setVoiceStatus] = React.useState('Voice idle');
  const recorder = React.useRef<MediaRecorder | null>(null);
  const stream = React.useRef<MediaStream | null>(null);
  const chunks = React.useRef<Blob[]>([]);

  React.useEffect(() => {
    fetch(API + '/api/health').then(r => r.json()).then(x =>
      setState(x.ollama_available ? `Local model ready · ${x.models.join(', ')}` : 'Backend ready · start Ollama to chat')
    ).catch(() => setState('Backend offline · start GOPALUH backend'));
    return () => { stream.current?.getTracks().forEach(track => track.stop()); };
  }, []);

  async function ask(message: string) {
    if (!message.trim() || busy) return;
    setItems(x => [...x, { role: 'user', content: message }]);
    setBusy(true);
    try {
      const r = await fetch(API + '/api/chat', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ message })
      });
      const d = await r.json();
      const answer = r.ok ? d.response : (d.detail || 'Request failed');
      setItems(x => [...x, { role: 'assistant', content: answer }]);
    } catch {
      setItems(x => [...x, { role: 'assistant', content: 'Cannot reach the local backend. Start it with the documented command.' }]);
    } finally { setBusy(false); }
  }

  async function send(e: React.FormEvent) {
    e.preventDefault();
    const message = text.trim();
    if (!message || busy) return;
    setText('');
    await ask(message);
  }

  async function startRecording() {
    if (!navigator.mediaDevices?.getUserMedia || !window.MediaRecorder) {
      setVoiceStatus('This browser does not support microphone recording.');
      return;
    }
    try {
      const audioStream = await navigator.mediaDevices.getUserMedia({ audio: true });
      stream.current = audioStream;
      chunks.current = [];
      const preferred = ['audio/webm;codecs=opus', 'audio/webm', 'audio/mp4'].find(type => MediaRecorder.isTypeSupported(type));
      const media = new MediaRecorder(audioStream, preferred ? { mimeType: preferred } : undefined);
      recorder.current = media;
      media.ondataavailable = event => { if (event.data.size) chunks.current.push(event.data); };
      media.onstop = async () => {
        audioStream.getTracks().forEach(track => track.stop());
        stream.current = null;
        const blob = new Blob(chunks.current, { type: media.mimeType || 'audio/webm' });
        if (!blob.size) { setVoiceStatus('No audio was captured.'); return; }
        const form = new FormData();
        const ext = (media.mimeType || '').includes('mp4') ? 'm4a' : 'webm';
        form.append('file', blob, 'recording.' + ext);
        form.append('language', 'auto');
        setVoiceStatus('Transcribing locally…');
        try {
          const response = await fetch(API + '/api/voice/transcribe', { method: 'POST', body: form });
          const data = await response.json();
          if (!response.ok) throw new Error(data.detail || 'Transcription failed');
          setVoiceStatus('Recognized · ' + data.language);
          await ask(data.text);
        } catch (error) {
          setVoiceStatus(error instanceof Error ? error.message : 'Voice transcription failed');
        }
      };
      media.start();
      setRecording(true);
      setVoiceStatus('Recording · click Stop when finished');
    } catch {
      setVoiceStatus('Microphone permission was denied or unavailable.');
    }
  }

  function stopRecording() {
    if (recorder.current && recorder.current.state !== 'inactive') recorder.current.stop();
    setRecording(false);
  }

  function speak(message: string) {
    if (!('speechSynthesis' in window)) { setVoiceStatus('Speech output is not supported by this browser.'); return; }
    window.speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(message);
    utterance.lang = 'ta-IN';
    utterance.rate = 0.95;
    window.speechSynthesis.speak(utterance);
  }

  return <main>
    <aside>
      <div className="brand"><span className="orb">G</span><div><b>GOPALUH</b><small>PERSONAL AI</small></div></div>
      <nav><div className="active">◈　 Chat</div><div>◷　 Tasks</div><div>⌑　 Memory</div><div>⚙　 Settings</div></nav>
      <div className="local"><i/>LOCAL FIRST<small>{state}</small></div>
    </aside>
    <section>
      <header><div><small>YOUR ASSISTANT</small><h1>Good to see you.</h1></div><span className="badge">●　Private session</span></header>
      <article>{items.length === 0 ? <div className="welcome"><div className="bigorb">G</div><h2>How can I help?</h2><p>Ask naturally in Tamil, Tanglish, or English.</p><div className="suggestions"><button onClick={() => setText('Help me plan a Python project')}>Plan a project <span>↗</span></button><button onClick={() => setText('What can you help me with?')}>Explore capabilities <span>↗</span></button></div></div> : items.map((m, i) => <div className={'message ' + m.role} key={i}><label>{m.role === 'user' ? 'YOU' : 'GOPALUH'}</label><p>{m.content}</p>{m.role === 'assistant' && <button className="speak" onClick={() => speak(m.content)}>🔊 Read aloud</button>}</div>)}</article>
      <div className="voice-status">{voiceStatus}</div>
      <form onSubmit={send}>
        <textarea value={text} onChange={e => setText(e.target.value)} placeholder="Message GOPALUH…" onKeyDown={e => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); void send(e); } }} />
        <button type="button" className="mic" onClick={recording ? stopRecording : startRecording} disabled={busy}>{recording ? '■' : '🎙'}</button>
        <button type="submit" disabled={busy || !text.trim()}>{busy ? '…' : '↑'}</button>
        <small>Enter to send · Shift+Enter for a new line · microphone recording is user-controlled</small>
      </form>
    </section>
  </main>;
}

createRoot(document.getElementById('root')!).render(<App />);
