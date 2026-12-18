import { useCallback, useEffect, useMemo, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { invoke } from '@tauri-apps/api/core';
import './style.css';

type Mod = { name: string; enabled: boolean; locked: boolean };
type Hit = { project_id: string; title: string; description: string; author: string };

const VERSIONS = ['1.21.1'];

type Status = { minecraft: boolean; client: boolean; fabric: boolean };
type Update = { state: 'checking' } | { state: 'error' } | { state: 'ok'; current: string; latest: string; newer: boolean };

function useStatus(version: string) {
  const [status, setStatus] = useState<Status | null>(null);
  useEffect(() => {
    let stale = false;
    setStatus(null);
    const load = () => invoke<Status>('status', { version }).then(s => { if (!stale) setStatus(s); }).catch(() => {});
    load();
    const t = setInterval(load, 4000);
    return () => { stale = true; clearInterval(t); };
  }, [version]);
  return status;
}

function useUpdate(): [Update, () => void] {
  const [update, setUpdate] = useState<Update>({ state: 'checking' });
  const check = useCallback(() => {
    setUpdate({ state: 'checking' });
    invoke<{ current: string; latest: string; newer: boolean }>('check_update')
      .then(u => setUpdate({ state: 'ok', ...u }))
      .catch(() => setUpdate({ state: 'error' }));
  }, []);
  useEffect(check, [check]);
  return [update, check];
}

function updateText(u: Update) {
  if (u.state === 'checking') return 'Checking for updates…';
  if (u.state === 'error') return "Couldn't check for updates";
  return u.newer ? `Version ${u.latest} is out` : `Up to date (v${u.current})`;
}

function Splash({ status, update, version, done }: { status: Status | null; update: Update; version: string; done: () => void }) {
  const [step, setStep] = useState(0);
  const [leaving, setLeaving] = useState(false);
  const steps: [string, boolean | null][] = [
    ['Finding Minecraft', status ? status.minecraft : null],
    [`VIBEHACK for ${version}`, status ? status.client : null],
    ['Fabric API', status ? status.fabric : null],
    [updateText(update), update.state === 'checking' ? null : update.state === 'ok'],
  ];
  const waiting = step < steps.length && steps[step][1] === null;
  // Opening: a wall of meaningless purple code scrolls up, then the name appears.
  const [reveal, setReveal] = useState(false);
  useEffect(() => { const t = setTimeout(() => setReveal(true), 2300); return () => clearTimeout(t); }, []);
  const code = useMemo(() => {
    const glyphs = '0123456789abcdef!#$%&*+-<>=?@[]{}/\\|~^アイウエオカキクケコ';
    const line = () => Array.from({ length: 12 + Math.floor(Math.random() * 40) }, () => glyphs[Math.floor(Math.random() * glyphs.length)]).join(' ');
    return Array.from({ length: 64 }, line);
  }, []);
  useEffect(() => {
    if (waiting || !reveal) return;
    if (step < steps.length) { const t = setTimeout(() => setStep(step + 1), 420); return () => clearTimeout(t); }
    const t = setTimeout(() => setLeaving(true), 450);
    return () => clearTimeout(t);
  }, [step, waiting, reveal, steps.length]);
  useEffect(() => {
    if (!leaving) return;
    const t = setTimeout(done, 500);
    return () => clearTimeout(t);
  }, [leaving, done]);
  // Never trap anyone on the splash, even if a check hangs.
  useEffect(() => { const t = setTimeout(() => setLeaving(true), 8000); return () => clearTimeout(t); }, []);
  return (
    <div className={'splash' + (reveal ? ' reveal' : '') + (leaving ? ' leaving' : '')} onClick={() => setLeaving(true)}>
      <div className="code" aria-hidden><div>{[...code, ...code].map((l, i) => <p key={i}>{l}</p>)}</div></div>
      <div className="cube"><i /><i /><i /><i /></div>
      <h1>{[...'VIBEHACK'].map((c, i) => <b key={i} className={i > 3 ? 'pink' : ''} style={{ animationDelay: `${i * 55}ms` }}>{c}</b>)}</h1>
      <div className="bar"><i style={{ transform: `scaleX(${step / steps.length})` }} /></div>
      <ul>{steps.map(([label, ok], i) => (
        <li key={i} className={i < step ? (ok ? 'ok' : 'bad') : i === step ? 'now' : ''}>{label}</li>
      ))}</ul>
      <small>click to skip</small>
    </div>
  );
}

function Picker({ version, pick, close }: { version: string; pick: (v: string) => void; close: () => void }) {
  const [query, setQuery] = useState('');
  const [installed, setInstalled] = useState<string[] | null>(null);
  useEffect(() => {
    invoke<string[]>('installed_versions').then(setInstalled).catch(() => {});
    const key = (e: KeyboardEvent) => { if (e.key === 'Escape') close(); };
    addEventListener('keydown', key);
    return () => removeEventListener('keydown', key);
  }, [close]);
  const shown = VERSIONS.filter(v => v.includes(query.trim()));
  return (
    <div className="veil" onClick={close}>
      <div className="picker" role="dialog" aria-label="Choose a Minecraft version" onClick={e => e.stopPropagation()}>
        <input autoFocus placeholder="Search versions…" value={query} onChange={e => setQuery(e.target.value)} />
        <div className="scroll">
          {['1.21', '1.20'].map(group => {
            const list = shown.filter(v => v === group || v.startsWith(group + '.'));
            return list.length > 0 && <section key={group}>
              <h3>Minecraft {group}</h3>
              <div className="grid">{list.map(v => (
                <button key={v} className={v === version ? 'on' : ''} onClick={() => { pick(v); close(); }}>
                  {v}{installed && <small className={installed.includes(v) ? 'yes' : ''}>{installed.includes(v) ? 'installed' : 'not installed'}</small>}
                </button>
              ))}</div>
            </section>;
          })}
          {shown.length === 0 && <p className="none">No supported version matches that.</p>}
        </div>
      </div>
    </div>
  );
}

function Home({ version, setVersion, status, update, recheck }: { version: string; setVersion: (v: string) => void; status: Status | null; update: Update; recheck: () => void }) {
  const [message, setMessage] = useState('');
  const [picking, setPicking] = useState(false);
  const close = useCallback(() => setPicking(false), []);
  const run = (cmd: string, ok: string) => async () => {
    setMessage('');
    try { await invoke(cmd, { version }); setMessage(ok); } catch (e) { setMessage(String(e)); }
  };
  const light = (label: string, ok: boolean | undefined) => (
    <span className={'light ' + (ok === undefined ? 'wait' : ok ? 'ok' : 'bad')}><i />{label}</span>
  );
  return (
    <>
      <div className="card">
        <h1>VIBE<span>HACK</span></h1>
        <p className="tag">YOUR GAME. YOUR VIBE.</p>
        <button className="play" onClick={run('play', `Opening Minecraft Launcher. Pick VIBEHACK ${version} and press Play.`)}>PLAY</button>
        <button className="ver" onClick={() => setPicking(true)}>Minecraft {version} · Fabric <span>change</span></button>
        <div className="lights">
          {light('Minecraft', status?.minecraft)}
          {light('VIBEHACK', status?.client)}
          {light('Fabric API', status?.fabric)}
        </div>
        <div className="row">
          <button onClick={run('open_mods', '')}>Mods folder</button>
          <button onClick={run('open_logs', '')}>Logs folder</button>
        </div>
        <p className="status">{message}</p>
        <div className={'update' + (update.state === 'ok' && update.newer ? ' new' : '')}>
          <span>{updateText(update)}</span>
          {update.state === 'ok' && update.newer && <button onClick={() => invoke('open_download').catch(e => setMessage(String(e)))}>Download</button>}
          {update.state === 'error' && <button onClick={recheck}>Try again</button>}
        </div>
      </div>
      {picking && <Picker version={version} pick={v => { setVersion(v); setMessage(''); }} close={close} />}
    </>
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
                ? act(m.name, async () => { await invoke('remove_mod', { version, name: m.name }); return 'Uninstalled. A copy is in .vibehack\\removed-mods'; })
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
  const status = useStatus(version);
  const [update, recheck] = useUpdate();
  const [splash, setSplash] = useState(true);
  const endSplash = useCallback(() => setSplash(false), []);
  return (
    <main>
      <Scene />
      {splash && <Splash status={status} update={update} version={version} done={endSplash} />}
      <nav>
        <button className={tab === 'home' ? 'on' : ''} onClick={() => setTab('home')}>Home</button>
        <button className={tab === 'mods' ? 'on' : ''} onClick={() => setTab('mods')}>Mods</button>
      </nav>
      {tab === 'home' ? <Home version={version} setVersion={setVersion} status={status} update={update} recheck={recheck} /> : <Mods key={version} version={version} />}
    </main>
  );
}
createRoot(document.getElementById('root')!).render(<App />);
