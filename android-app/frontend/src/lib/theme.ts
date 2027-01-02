export const PALETTES = {
  Blue: '#168BFF',
  Purple: '#A36BFF',
  Green: '#20C98B',
  Red: '#F34C62',
  Orange: '#F58932',
  Pink: '#EC58AF',
} as const;

export type Theme = {
  mode: 'light' | 'dark' | 'system';
  primary: string;
  accent: string;
};
export const DEFAULT_THEME: Theme = { mode: 'system', primary: PALETTES.Blue, accent: '#57C5FF' };
const KEY = 'gopaluh.theme.v1';
const color = (v: unknown): v is string => typeof v === 'string' && /^#[0-9a-f]{6}$/i.test(v);
let active: Theme = DEFAULT_THEME;

function readable(hex: string, background: string): string {
  const rgb = (h: string) => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16));
  const luminance = (v: number[]) => v.map(n => {
    const c = n / 255;
    return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  }).reduce((a, c, i) => a + c * [0.2126, 0.7152, 0.0722][i], 0);
  const bg = luminance(rgb(background));
  const target = bg > 0.5 ? 0 : 255;
  let values = rgb(hex);
  for (let i = 0; i < 20; i++) {
    const l = luminance(values);
    if ((Math.max(l, bg) + 0.05) / (Math.min(l, bg) + 0.05) >= 4.5) break;
    values = values.map(n => Math.round(n + (target - n) * 0.12));
  }
  return '#' + values.map(n => n.toString(16).padStart(2, '0')).join('');
}

export function savedTheme(): Theme {
  try {
    const raw = localStorage.getItem(KEY);
    const legacy = raw ? {} : JSON.parse(localStorage.getItem('openjarvis-settings') || '{}');
    const s = raw ? JSON.parse(raw) : { mode: legacy.theme };
    return {
      mode: ['light', 'dark', 'system'].includes(s.mode) ? s.mode : DEFAULT_THEME.mode,
      primary: color(s.primary) ? s.primary : DEFAULT_THEME.primary,
      accent: color(s.accent) ? s.accent : DEFAULT_THEME.accent,
    };
  } catch { return { ...DEFAULT_THEME }; }
}
export function activeTheme(): Theme { return active; }
export function applyTheme(theme: Theme): void {
  active = { ...theme };
  const root = document.documentElement;
  root.dataset.gopaluhTheme = theme.mode === 'system'
    ? (window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light')
    : theme.mode;
  root.classList.toggle('dark', root.dataset.gopaluhTheme === 'dark');
  root.classList.toggle('light', root.dataset.gopaluhTheme === 'light');
  root.style.setProperty('--gopaluh-primary', theme.primary);
  root.style.setProperty('--gopaluh-accent', theme.accent);
  const bg = root.dataset.gopaluhTheme === 'light' ? '#f1f7ff' : '#07111f';
  root.style.setProperty('--gopaluh-primary-ink', readable(theme.primary, bg));
  root.style.setProperty('--gopaluh-accent-ink', readable(theme.accent, bg));
}
export function saveTheme(theme: Theme): void {
  try { localStorage.setItem(KEY, JSON.stringify(theme)); } catch { /* storage may be unavailable */ }
  applyTheme(theme);
}
export function initTheme(): void {
  const media = window.matchMedia('(prefers-color-scheme: dark)');
  applyTheme(savedTheme());
  media.addEventListener('change', () => { if (active.mode === 'system') applyTheme(active); });
}
