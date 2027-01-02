import { useEffect, useState } from 'react';
import { GopaluhLogo } from './GopaluhLogo';
import { applyTheme, DEFAULT_THEME, PALETTES, savedTheme, saveTheme, type Theme } from '../lib/theme';

export function ThemeEditor() {
  const [draft, setDraft] = useState<Theme>(savedTheme);
  const [message, setMessage] = useState('');
  useEffect(() => {
    applyTheme(draft);
    return () => { applyTheme(savedTheme()); };
  }, [draft]);
  const change = (patch: Partial<Theme>) => { setMessage(''); setDraft(d => ({ ...d, ...patch })); };
  return (
    <section className="gopaluh-theme-editor" aria-label="Theme customization">
      <h3>Theme customization</h3>
      <fieldset>
        <legend>Appearance</legend>
        <div className="theme-modes">
          {(['light', 'dark', 'system'] as const).map(mode => (
            <button key={mode} type="button" aria-pressed={draft.mode === mode} onClick={() => change({ mode })}>
              {mode[0].toUpperCase() + mode.slice(1)}
            </button>
          ))}
        </div>
      </fieldset>
      <fieldset>
        <legend>Primary colour</legend>
        <div className="theme-palette">
          {Object.entries(PALETTES).map(([name, value]) => (
            <button key={name} type="button" aria-label={name} title={name} aria-pressed={draft.primary.toUpperCase() === value.toUpperCase()}
              style={{ background: value }} onClick={() => change({ primary: value })} />
          ))}
        </div>
      </fieldset>
      <label>Custom primary colour <input type="color" value={draft.primary} onChange={e => change({ primary: e.target.value })} /></label>
      <label>Accent colour <input type="color" value={draft.accent} onChange={e => change({ accent: e.target.value })} /></label>
      <div className="theme-preview" aria-label="Theme preview">
        <GopaluhLogo size={40} /><span>GOPALUH preview</span><i />
      </div>
      <div className="theme-modes">
        <button type="button" onClick={() => { saveTheme(draft); setMessage('Theme saved'); }}>Apply theme</button>
        <button type="button" onClick={() => { setDraft({ ...DEFAULT_THEME }); setMessage('Default preview'); }}>Reset preview</button>
      </div>
      <p role="status">{message || 'Changes are previewed until you apply them.'}</p>
    </section>
  );
}
