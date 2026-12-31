import React from 'react';
import { createRoot } from 'react-dom/client';
import './style.css';
import './views.css';

const API = 'http://127.0.0.1:8000/api';
type Message = { role: 'user' | 'assistant'; content: string };
type Task = { id: string; description: string; status: string; progress: number; error?: string; logs: {at:string;message:string}[] };
type Memory = { id: string; content: string; category: string; created_at: string };
type Story = { title: string; summary: string; source: string; url: string; published_at?: string };

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(`${API}${path}`, { ...init, headers: { 'Content-Type': 'application/json', ...init?.headers } });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.detail || `Request failed (${response.status})`);
  return data as T;
}

function App() {
  const [page, setPage] = React.useState('Chat');
  const [messages, setMessages] = React.useState<Message[]>([]);
  const [text, setText] = React.useState('');
  const [busy, setBusy] = React.useState(false);
  const [status, setStatus] = React.useState('Connecting to local backend…');
  const [models, setModels] = React.useState<string[]>([]);
  const [model, setModel] = React.useState('');
  const [tasks, setTasks] = React.useState<Task[]>([]);
  const [taskText, setTaskText] = React.useState('');
  const [memories, setMemories] = React.useState<Memory[]>([]);
  const [memoryText, setMemoryText] = React.useState('');
  const [editingMemory, setEditingMemory] = React.useState<string | null>(null);
  const [editingText, setEditingText] = React.useState('');
  const [stories, setStories] = React.useState<Story[]>([]);
  const [briefing, setBriefing] = React.useState('');
  const [error, setError] = React.useState('');
  const [loading, setLoading] = React.useState(false);
  const [recording, setRecording] = React.useState(false);
  const [voiceStatus, setVoiceStatus] = React.useState('Voice idle');
  const recorder = React.useRef<MediaRecorder | null>(null);
  const audioStream = React.useRef<MediaStream | null>(null);
  const audioChunks = React.useRef<Blob[]>([]);
  const speakingAudio = React.useRef<HTMLAudioElement | null>(null);

  const refreshHealth = React.useCallback(async () => {
    try {
      const health = await request<{ollama_available:boolean;models:string[]}>('/health');
      setModels(health.models); setModel(current => current && health.models.includes(current) ? current : (health.models[0] || ''));
      setStatus(health.ollama_available ? `Local Ollama · ${health.models.length} model${health.models.length === 1 ? '' : 's'}` : 'Backend online · Ollama unavailable');
    } catch (e) { setStatus('Backend unreachable'); setError(e instanceof Error ? e.message : String(e)); }
  }, []);

  const loadMessages = React.useCallback(async () => {
    try { setMessages(await request<Message[]>('/conversation')); } catch (e) { setError(e instanceof Error ? e.message : String(e)); }
  }, []);
  const loadTasks = React.useCallback(async () => {
    try { setTasks(await request<Task[]>('/tasks')); } catch (e) { setError(e instanceof Error ? e.message : String(e)); }
  }, []);
  const loadMemories = React.useCallback(async () => {
    try { setMemories(await request<Memory[]>('/memories')); } catch (e) { setError(e instanceof Error ? e.message : String(e)); }
  }, []);
  const loadNews = React.useCallback(async () => {
    try { setStories(await request<Story[]>('/news')); } catch (e) { setError(e instanceof Error ? e.message : String(e)); }
  }, []);

  React.useEffect(() => {
    void refreshHealth(); void loadMessages();
    return () => { audioStream.current?.getTracks().forEach(track=>track.stop()); speakingAudio.current?.pause(); window.speechSynthesis?.cancel(); };
  }, [refreshHealth, loadMessages]);
  React.useEffect(() => {
    if (page === 'Tasks') void loadTasks();
    if (page === 'Memory') void loadMemories();
    if (page === 'AI News') void loadNews();
  }, [page, loadTasks, loadMemories, loadNews]);
  React.useEffect(() => {
    if (page !== 'Tasks' || !tasks.some(t => ['PLANNING','EXECUTING','VERIFYING','WAITING_FOR_APPROVAL'].includes(t.status))) return;
    const timer = window.setInterval(() => void loadTasks(), 1800);
    return () => window.clearInterval(timer);
  }, [page, tasks, loadTasks]);

  async function ask(message: string) {
    if (!message.trim() || busy) return;
    setError(''); setMessages(items => [...items, {role:'user',content:message}]); setBusy(true);
    try { const result = await request<{response:string}>('/chat', {method:'POST',body:JSON.stringify({message, model:model || undefined})}); setMessages(items => [...items,{role:'assistant',content:result.response}]); }
    catch (e) { setMessages(items => [...items,{role:'assistant',content:`GOPALUH could not answer: ${e instanceof Error ? e.message : String(e)}`}]); }
    finally { setBusy(false); }
  }
  async function sendMessage(event: React.FormEvent) {
    event.preventDefault(); const message = text.trim(); if (!message || busy) return;
    setText(''); await ask(message);
  }

  async function startRecording() {
    if (!navigator.mediaDevices?.getUserMedia || !window.MediaRecorder) { setVoiceStatus('This browser does not support microphone recording.'); return; }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({audio:true});
      audioStream.current = stream; audioChunks.current = [];
      const mime = ['audio/webm;codecs=opus','audio/webm','audio/mp4'].find(type=>MediaRecorder.isTypeSupported(type));
      const media = new MediaRecorder(stream, mime ? {mimeType:mime} : undefined);
      recorder.current = media;
      media.ondataavailable = event=>{if(event.data.size) audioChunks.current.push(event.data)};
      media.onstop = async ()=>{
        stream.getTracks().forEach(track=>track.stop()); audioStream.current=null;
        const blob=new Blob(audioChunks.current,{type:media.mimeType||'audio/webm'});
        if(!blob.size){setVoiceStatus('No audio was captured.');return;}
        const form=new FormData(); const ext=(media.mimeType||'').includes('mp4')?'m4a':'webm';
        form.append('file',blob,'recording.'+ext); form.append('language','auto'); setVoiceStatus('Transcribing on this PC…');
        try {
          const response=await fetch(`${API}/voice/transcribe`,{method:'POST',body:form}); const data=await response.json();
          if(!response.ok) throw new Error(data.detail||'Local transcription failed');
          setVoiceStatus(`Recognized ${data.language} · ${data.model}`); await ask(data.text);
        } catch(e) {setVoiceStatus(e instanceof Error?e.message:'Voice transcription failed');}
      };
      media.start(); setRecording(true); setVoiceStatus('Microphone active · click Stop to finish');
    } catch { setVoiceStatus('Microphone permission was denied or unavailable.'); }
  }
  function stopRecording() { if(recorder.current&&recorder.current.state!=='inactive') recorder.current.stop(); setRecording(false); }
  async function speak(text:string) {
    stopSpeaking(); setVoiceStatus('Generating Tamil speech locally…');
    try {
      const response=await fetch(`${API}/voice/speak`,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({text})});
      if(!response.ok){const data=await response.json().catch(()=>({}));throw new Error(data.detail||'Local Tamil voice is unavailable');}
      const url=URL.createObjectURL(await response.blob()); const audio=new Audio(url); speakingAudio.current=audio;
      audio.onended=()=>{URL.revokeObjectURL(url);speakingAudio.current=null;setVoiceStatus('Voice idle')};
      audio.onerror=()=>{URL.revokeObjectURL(url);speakingAudio.current=null;setVoiceStatus('Tamil audio playback failed')};
      await audio.play(); setVoiceStatus('Speaking Tamil · click Stop voice to interrupt');
    } catch(e) {setVoiceStatus(e instanceof Error?e.message:'Local Tamil speech failed');}
  }
  function stopSpeaking() {
    const audio=speakingAudio.current;
    if(audio){audio.pause();audio.currentTime=0;if(audio.src.startsWith('blob:'))URL.revokeObjectURL(audio.src);speakingAudio.current=null;}
    window.speechSynthesis?.cancel();
    setVoiceStatus('Voice idle');
  }

  async function createTask(event: React.FormEvent) {
    event.preventDefault(); const description = taskText.trim(); if (!description) return;
    setError(''); setLoading(true);
    try { const task = await request<Task>('/tasks',{method:'POST',body:JSON.stringify({description})}); setTaskText(''); await request(`/tasks/${task.id}/run`,{method:'POST'}); await loadTasks(); }
    catch (e) { setError(e instanceof Error ? e.message : String(e)); }
    finally { setLoading(false); }
  }
  async function cancelTask(id:string) {
    try { await request(`/tasks/${id}/cancel`,{method:'POST'}); await loadTasks(); }
    catch(e) { setError(e instanceof Error ? e.message : String(e)); }
  }
  async function saveMemory(event:React.FormEvent) {
    event.preventDefault(); if (!memoryText.trim()) return;
    try { await request('/memories',{method:'POST',body:JSON.stringify({content:memoryText,category:'user'})}); setMemoryText(''); await loadMemories(); }
    catch(e) { setError(e instanceof Error ? e.message : String(e)); }
  }
  async function deleteMemory(id:string) {
    try { await request(`/memories/${id}`,{method:'DELETE'}); await loadMemories(); }
    catch(e) { setError(e instanceof Error ? e.message : String(e)); }
  }
  async function updateMemory(memory:Memory) {
    try { await request(`/memories/${memory.id}`,{method:'PUT',body:JSON.stringify({content:editingText,category:memory.category})}); setEditingMemory(null); await loadMemories(); }
    catch(e) { setError(e instanceof Error ? e.message : String(e)); }
  }
  async function refreshNews() {
    setLoading(true); setError('');
    try { const result=await request<{items:Story[]}>('/news/refresh',{method:'POST'}); setStories(result.items); }
    catch(e) { setError(e instanceof Error ? e.message : String(e)); }
    finally { setLoading(false); }
  }
  async function makeBriefing() {
    setLoading(true); setError('');
    try { const result=await request<{text:string}>('/news/briefing',{method:'POST'}); setBriefing(result.text); }
    catch(e) { setError(e instanceof Error ? e.message : String(e)); }
    finally { setLoading(false); }
  }
  function speakBriefing() {
    if (!('speechSynthesis' in window)) { setError('This browser has no speech synthesis support.'); return; }
    window.speechSynthesis.cancel(); const utterance=new SpeechSynthesisUtterance(briefing); utterance.lang='ta-IN'; window.speechSynthesis.speak(utterance);
  }

  const nav=['Chat','Tasks','Memory','AI News','Settings'];
  return <main>
    <aside><div className="brand"><span className="orb">G</span><div><b>GOPALUH</b><small>PERSONAL AI</small></div></div>
      <nav>{nav.map(item=><button className={page===item?'active':''} key={item} onClick={()=>{setPage(item);setError('')}}>{item==='Chat'?'◈':item==='Tasks'?'◷':item==='Memory'?'⌑':item==='AI News'?'◉':'⚙'}　{item}</button>)}</nav>
      <div className="local"><i className={status.includes('Ollama ·')?'online':''}/>{status}<small>Requests stay on this PC unless you explicitly configure an optional provider.</small></div>
    </aside>
    <section><header><div><small>YOUR ASSISTANT</small><h1>{page==='Chat'?'Good to see you.':page}</h1></div>
      {page==='Chat'&&<label className="model-picker">MODEL<select value={model} onChange={e=>setModel(e.target.value)} disabled={!models.length}><option value="">{models.length?'Choose local model':'No local models'}</option>{models.map(x=><option key={x}>{x}</option>)}</select></label>}
      <button className="icon-btn" title="Refresh backend status" onClick={()=>void refreshHealth()}>↻</button></header>
      {error&&<div className="error" role="alert">{error}<button onClick={()=>setError('')}>×</button></div>}
      {page==='Chat'&&<><article className="chat-scroll">{messages.length===0?<div className="welcome"><div className="bigorb">G</div><h2>How can I help?</h2><p>Chat in Tamil, Tanglish, or English. Local model required for replies.</p><div className="suggestions"><button onClick={()=>setText('Help me plan a Python project')}>Plan a project <span>↗</span></button><button onClick={()=>setText('What can you help me with?')}>Explore capabilities <span>↗</span></button></div></div>:messages.map((m,i)=><div className={'message '+m.role} key={i}><label>{m.role==='user'?'YOU':'GOPALUH'}</label><p>{m.content}</p>{m.role==='assistant'&&<button className="subtle" onClick={()=>speak(m.content)}>🔊 Read aloud</button>}</div>)}</article><div className="voice-status" aria-live="polite">{voiceStatus}</div><form className="composer" onSubmit={sendMessage}><textarea value={text} onChange={e=>setText(e.target.value)} placeholder="Message GOPALUH…" onKeyDown={e=>{if(e.key==='Enter'&&!e.shiftKey){e.preventDefault();void sendMessage(e)}}}/><button type="button" className="subtle mic" onClick={recording?stopRecording:startRecording} disabled={busy}>{recording?'■ Stop':'🎙 Push to talk'}</button><button type="submit" disabled={busy||!text.trim()}>{busy?'…':'↑'}</button><small>Enter to send · Shift+Enter for a new line · microphone is active only while recording</small></form></>}
      {page==='Tasks'&&<div className="page-body"><form className="inline-form" onSubmit={createTask}><input value={taskText} onChange={e=>setTaskText(e.target.value)} placeholder="Describe a task for the local agent"/><button disabled={loading||!taskText.trim()}>{loading?'Starting…':'Plan & run'}</button></form><div className="card-list">{tasks.map(t=><div className="card" key={t.id}><div className="card-head"><b>{t.description}</b><span className={'status '+t.status.toLowerCase()}>{t.status.replace(/_/g,' ')}</span></div><div className="progress"><i style={{width:`${t.progress}%`}}/></div>{t.error&&<p className="error-text">{t.error}</p>}<small>{t.logs?.slice(-1)[0]?.message||'Task recorded'}</small>{!['COMPLETED','FAILED','CANCELLED'].includes(t.status)&&<button className="subtle" onClick={()=>void cancelTask(t.id)}>Cancel task</button>}</div>)}{tasks.length===0&&<p className="muted">No tasks yet. Tasks use the configured local model and bounded tools.</p>}</div></div>}
      {page==='Memory'&&<div className="page-body"><form className="inline-form" onSubmit={saveMemory}><input value={memoryText} onChange={e=>setMemoryText(e.target.value)} placeholder="Add a preference or note to remember"/><button disabled={!memoryText.trim()}>Save memory</button><a className="button-link" href={`${API}/memories/export`} download="gopaluh-memories.json">Export JSON</a></form><div className="card-list">{memories.map(m=><div className="card memory-card" key={m.id}><div className="memory-content"><span className="status">{m.category}</span>{editingMemory===m.id?<input className="edit-memory" value={editingText} onChange={e=>setEditingText(e.target.value)}/>:<p>{m.content}</p>}<small>{new Date(m.created_at).toLocaleString()}</small></div><div className="memory-actions">{editingMemory===m.id?<><button className="subtle" onClick={()=>void updateMemory(m)}>Save</button><button className="subtle" onClick={()=>setEditingMemory(null)}>Cancel</button></>:<button className="subtle" onClick={()=>{setEditingMemory(m.id);setEditingText(m.content)}}>Edit</button>}<button className="subtle danger" onClick={()=>void deleteMemory(m.id)}>Delete</button></div></div>)}{memories.length===0&&<p className="muted">No saved memories.</p>}</div></div>}
      {page==='AI News'&&<div className="page-body"><div className="toolbar"><button onClick={()=>void refreshNews()} disabled={loading}>{loading?'Refreshing…':'Refresh RSS feeds'}</button><button className="secondary" onClick={()=>void makeBriefing()} disabled={loading||!stories.length}>Tamil briefing</button>{briefing&&<button className="secondary" onClick={()=>void speak(briefing)}>Speak briefing locally</button>}{briefing&&<button className="subtle" onClick={stopSpeaking}>Stop voice</button>}</div>{briefing&&<div className="card briefing"><b>Spoken Tamil briefing</b><p>{briefing}</p><small>Speech is generated by the configured local Piper Tamil voice.</small></div>}<div className="card-list">{stories.map((s,i)=><div className="card" key={s.url+i}><div className="card-head"><b>{s.title}</b><small>{s.published_at?new Date(s.published_at).toLocaleDateString():'Date unavailable'} · {s.source}</small></div><p>{s.summary}</p><a href={s.url} target="_blank" rel="noreferrer">Open original source ↗</a></div>)}{stories.length===0&&<p className="muted">No saved stories. Refresh feeds to collect public RSS items.</p>}</div></div>}
      {page==='Settings'&&<div className="page-body"><div className="card"><b>Local model status</b><p>{models.length?models.join(', '):'No Ollama models detected.'}</p><small>Ollama URL is configured by GOPALUH_OLLAMA_URL. Cloud models are not selected by this screen.</small></div><div className="card"><b>Voice input</b><p>Push-to-talk local transcription uses faster-whisper when installed.</p><small>Microphone access starts only after pressing Push to talk; Stop ends capture. No wake word is enabled.</small></div><div className="card"><b>Tamil speech output</b><p>Local Piper Rasa Tamil voice. Install its model separately using the setup instructions.</p><small>Speech generation stays on this PC.</small></div><div className="card"><b>Backend</b><p>{status}</p><small>FastAPI listens on 127.0.0.1:8000 by default.</small></div></div>}
    </section>
  </main>;
}

createRoot(document.getElementById('root')!).render(<App/>);
