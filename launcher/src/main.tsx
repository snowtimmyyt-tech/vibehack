import { useCallback, useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { invoke } from '@tauri-apps/api/core';
import './style.css';

type Mod = { name: string; enabled: boolean; locked: boolean };
type Hit = { project_id: string; title: string; description: string; author: string };

const VERSIONS = ['1.21.11', '1.21.10', '1.21.9', '1.21.8', '1.21.7', '1.21.6', '1.21.5', '1.21.4', '1.21.3', '1.21.2', '1.21.1', '1.21', '1.20.6', '1.20.5', '1.20.4', '1.20.3', '1.20.2', '1.20.1', '1.20'];

function Home({ version, setVersion }: { version: string; setVersion: (v: string) => void }) {
  const [status, setStatus] = useState('');
  const run = (cmd: string, ok: string) => async () => {
    setStatus('');
    try { await invoke(cmd, { version }); setStatus(ok); } catch (e) { setStatus(String(e)); }
  };
  return (
    <div className="card">
      <h1>VIBE<span>CLIENT</span></h1>
      <p className="tag">YOUR GAME. YOUR VIBE.</p>
      <button className="play" onClick={run('play', `Opening Minecraft Launcher. Pick VIBECLIENT ${version} and press Play.`)}>PLAY</button>
      <label className="ver">Minecraft
        <select value={version} onChange={e => { setVersion(e.target.value); setStatus(''); }}>
          {VERSIONS.map(v => <option key={v}>{v}</option>)}
        </select>
        Fabric</label>
      <div className="row">
        <button onClick={run('open_mods', '')}>Mods folder</button>
        <button onClick={run('open_logs', '')}>Logs folder</button>
      </div>
      <p className="status">{status}</p>
    </div>
  );
}

function Mods({ version }: { version: string }) {
  const [view, setView] = useState<'installed' | 'browse'>('installed');
  const [mods, setMods] = useState<Mod[]>([]);
  const [hits, setHits] = useState<Hit[]>([]);
  const [query, setQuery] = useState('');
  const [busy, setBusy] = useState('');
  const [status, setStatus] = useState('');
  const [confirm, setConfirm] = useState('');

  const refresh = useCallback(() =>
    invoke<Mod[]>('list_mods', { version }).then(setMods).catch(e => setStatus(String(e))), [version]);
  useEffect(() => { refresh(); }, [refresh]);
  useEffect(() => {
    if (view !== 'browse') return;
    let stale = false;
    const t = setTimeout(() => {
      invoke<Hit[]>('search_mods', { version, query })
        .then(h => { if (!stale) setHits(h); })
        .catch(e => { if (!stale) setStatus(String(e)); });
    }, 350);
    return () => { stale = true; clearTimeout(t); };
  }, [view, query, version]);

  const act = async (label: string, job: () => Promise<string>) => {
    setBusy(label); setStatus(''); setConfirm('');
    try { setStatus(await job()); } catch (e) { setStatus(String(e)); }
    await refresh(); setBusy('');
  };

  return (
    <div className="card wide">
      <div className="seg">
        <button className={view === 'installed' ? 'on' : ''} onClick={() => { setView('installed'); refresh(); }}>Installed</button>
        <button className={view === 'browse' ? 'on' : ''} onClick={() => setView('browse')}>Get mods</button>
      </div>
      {view === 'browse' && <input autoFocus placeholder="Search Modrinth… (Sodium, Iris, Zoomify)" value={query} onChange={e => setQuery(e.target.value)} />}
      <div className="list">
        {view === 'installed' && mods.map(m => (
          <div className="mod" key={m.name}>
            <div className="info"><b className={m.enabled ? '' : 'dim'}>{m.name.replace(/\.jar$/, '')}</b></div>
            {m.locked ? <small>Required</small> : <>
              <button className="small" disabled={!!busy} onClick={() => confirm === m.name
                ? act(m.name, async () => { await invoke('remove_mod', { version, name: m.name }); return 'Uninstalled. A copy is in .vibeclient\\removed-mods'; })
                : setConfirm(m.name)}>{confirm === m.name ? 'Sure?' : 'Uninstall'}</button>
              <button className={'switch' + (m.enabled ? ' on' : '')} disabled={!!busy} aria-label="Toggle mod"
                onClick={() => act(m.name, async () => { await invoke('toggle_mod', { version, name: m.name, enabled: !m.enabled }); return 'Saved. Restart Minecraft to apply.'; })}><i /></button>
            </>}
          </div>
        ))}
        {view === 'browse' && hits.map(h => (
          <div className="mod" key={h.project_id}>
            <div className="info"><b>{h.title}</b><span>{h.description}</span><small>by {h.author}</small></div>
            <button className="small get" disabled={!!busy} onClick={() => act(h.project_id, async () => {
              const added = await invoke<string[]>('install_mod', { version, project: h.project_id });
              return added.length ? `Installed ${added.length} file${added.length > 1 ? 's' : ''}. Restart Minecraft to apply.` : 'Already installed.';
            })}>{busy === h.project_id ? 'Installing…' : 'Install'}</button>
          </div>
        ))}
      </div>
      <p className="status">{status}</p>
    </div>
  );
}

const LAND = [3,3,4,5,5,4,3,2,2,3,4,6,7,7,6,4,3,3,2,2,3,5,6,5,4,4,3,2,3,4,5,4,3,3,4,5,6,6,5,4];

function Scene() {
  return (
    <div className="scene" aria-hidden="true">
      <div className="aura a" /><div className="aura b" /><div className="moon" />
      {Array.from({ length: 38 }, (_, i) => (
        <i key={i} className="star" style={{ left: `${(i * 37.7) % 100}%`, top: `${(i * 23.3) % 62}%`, animationDelay: `${(i % 7) * 0.45}s` }} />
      ))}
      {Array.from({ length: 12 }, (_, i) => (
        <i key={'s' + i} className="spark" style={{ left: `${(i * 8.6 + 3) % 100}%`, animationDelay: `-${(i * 1.7) % 9}s` }} />
      ))}
      <svg className="land" viewBox="0 0 40 7" preserveAspectRatio="none" shapeRendering="crispEdges">
        {LAND.map((h, x) => (
          <g key={x}>
            <rect x={x} y={7 - h} width="1.02" height={h} fill={x % 3 ? '#14071f' : '#190926'} />
            <rect x={x} y={7 - h} width="1.02" height="0.22" fill={x % 2 ? '#a21caf' : '#7e22ce'} />
          </g>
        ))}
      </svg>
    </div>
  );
}

function App() {
  const [tab, setTab] = useState<'home' | 'mods'>('home');
  const [version, setVersionState] = useState(() => {
    try { const v = localStorage.getItem('version'); if (v && VERSIONS.includes(v)) return v; } catch {}
    return '1.21.1';
  });
  const setVersion = (v: string) => {
    setVersionState(v);
    try { localStorage.setItem('version', v); } catch {}
  };
  return (
    <main>
      <Scene />
      <nav>
        <button className={tab === 'home' ? 'on' : ''} onClick={() => setTab('home')}>Home</button>
        <button className={tab === 'mods' ? 'on' : ''} onClick={() => setTab('mods')}>Mods</button>
      </nav>
      {tab === 'home' ? <Home version={version} setVersion={setVersion} /> : <Mods key={version} version={version} />}
    </main>
  );
}
createRoot(document.getElementById('root')!).render(<App />);
