import { useEffect, useState } from 'react';

type Theme = 'light' | 'dark';
const key = 'krickbuzz-theme';

function applyTheme(theme: Theme) {
  document.documentElement.dataset.theme = theme;
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', theme === 'light' ? '#eaf5e9' : '#030816');
}

export function useTheme() {
  const [theme, setTheme] = useState<Theme>(() => document.documentElement.dataset.theme === 'light' ? 'light' : 'dark');

  useEffect(() => {
    const media = window.matchMedia('(prefers-color-scheme: light)');
    const followSystem = () => {
      try { if (localStorage.getItem(key)) return; } catch { return; }
      const next = media.matches ? 'light' : 'dark';
      applyTheme(next);
      setTheme(next);
    };
    const sync = (event: StorageEvent) => {
      if (event.key !== key) return;
      const next = event.newValue === 'light' || event.newValue === 'dark' ? event.newValue : media.matches ? 'light' : 'dark';
      applyTheme(next);
      setTheme(next);
    };
    media.addEventListener('change', followSystem);
    window.addEventListener('storage', sync);
    return () => { media.removeEventListener('change', followSystem); window.removeEventListener('storage', sync); };
  }, []);

  const toggle = () => {
    const next = theme === 'dark' ? 'light' : 'dark';
    applyTheme(next);
    try { localStorage.setItem(key, next); } catch { /* Theme still works for this page. */ }
    setTheme(next);
  };
  return { theme, toggle };
}
