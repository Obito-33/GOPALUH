import { beforeEach, expect, it, vi } from 'vitest';
import { activeTheme, applyTheme, DEFAULT_THEME, PALETTES, savedTheme, saveTheme } from './theme';

beforeEach(() => {
  const values = new Map<string, string>();
  vi.stubGlobal('localStorage', { getItem: (key: string) => values.get(key) ?? null, setItem: (key: string, value: string) => values.set(key, value) });
  const root = { dataset: {} as Record<string, string>, style: { setProperty: vi.fn() }, classList: { toggle: vi.fn() } };
  vi.stubGlobal('document', { documentElement: root });
  vi.stubGlobal('window', { matchMedia: () => ({ matches: true }) });
});

it('defaults to electric blue and resolves system appearance', () => {
  expect(savedTheme()).toEqual(DEFAULT_THEME);
  expect(DEFAULT_THEME.primary).toBe(PALETTES.Blue);
  applyTheme(DEFAULT_THEME);
  expect(document.documentElement.dataset.gopaluhTheme).toBe('dark');
});

it('persists and restores custom colours and appearance', () => {
  const theme = { mode: 'light' as const, primary: '#123456', accent: '#abcdef' };
  saveTheme(theme);
  expect(savedTheme()).toEqual(theme);
  expect(activeTheme()).toEqual(theme);
  expect(document.documentElement.dataset.gopaluhTheme).toBe('light');
});

it('keeps preview separate from saved preferences', () => {
  applyTheme({ mode: 'dark', primary: PALETTES.Pink, accent: '#abcdef' });
  expect(savedTheme()).toEqual(DEFAULT_THEME);
  applyTheme(savedTheme());
  expect(activeTheme()).toEqual(DEFAULT_THEME);
});
