import { useEffect, useState } from 'react';
import { Download, WifiOff } from 'lucide-react';

interface InstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed'; platform: string }>;
}

function isStandalone() {
  return window.matchMedia('(display-mode: standalone)').matches
    || (navigator as Navigator & { standalone?: boolean }).standalone === true;
}

function isAppleMobile() {
  return /iPad|iPhone|iPod/.test(navigator.userAgent)
    || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
}

export function PwaControls() {
  const [installPrompt, setInstallPrompt] = useState<InstallPromptEvent | null>(null);
  const [installed, setInstalled] = useState(() => isStandalone());
  const [offline, setOffline] = useState(() => !navigator.onLine);
  const [showHelp, setShowHelp] = useState(false);
  const appleMobile = isAppleMobile();

  useEffect(() => {
    const onInstallPrompt = (event: Event) => {
      event.preventDefault();
      setInstallPrompt(event as InstallPromptEvent);
    };
    const onInstalled = () => { setInstalled(true); setInstallPrompt(null); setShowHelp(false); };
    const onOnline = () => setOffline(false);
    const onOffline = () => setOffline(true);
    window.addEventListener('beforeinstallprompt', onInstallPrompt);
    window.addEventListener('appinstalled', onInstalled);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('beforeinstallprompt', onInstallPrompt);
      window.removeEventListener('appinstalled', onInstalled);
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  const install = async () => {
    if (!installPrompt) { setShowHelp(value => !value); return; }
    await installPrompt.prompt();
    const choice = await installPrompt.userChoice;
    if (choice.outcome === 'accepted') setInstalled(true);
    setInstallPrompt(null);
  };

  return <>
    {offline && <span role="status" aria-live="polite" className="inline-flex items-center gap-1.5 rounded-full border border-amber-300/25 bg-amber-300/10 px-2.5 py-1.5 text-[10px] font-semibold text-amber-200 sm:text-xs">
      <WifiOff size={13} /> Saved scorecard
    </span>}
    {!installed && (installPrompt || appleMobile) && <div className="relative">
      <button type="button" onClick={() => void install()} aria-expanded={showHelp} aria-haspopup={appleMobile && !installPrompt ? 'dialog' : undefined}
        className="inline-flex h-11 items-center gap-1.5 rounded-lg border border-pitch-400/30 bg-pitch-400/10 px-2.5 text-xs font-semibold text-pitch-200 transition hover:bg-pitch-400/20 sm:px-3"
        title="Install KRICKBUZZ LIVE">
        <Download size={15} /><span className="hidden sm:inline">Install</span>
      </button>
      {showHelp && appleMobile && !installPrompt && <div role="dialog" aria-label="Install KRICKBUZZ LIVE" className="absolute right-0 top-12 z-50 w-64 rounded-xl border border-white/10 bg-night-900 p-4 text-sm text-slate-200 shadow-2xl">
        <p className="font-semibold text-white">Add KRICKBUZZ to your Home Screen</p>
        <p className="mt-2 text-xs leading-relaxed text-slate-300">In Safari, tap Share, then choose “Add to Home Screen” to keep the live scorecard one tap away.</p>
        <button type="button" onClick={() => setShowHelp(false)} className="mt-3 text-xs font-semibold text-pitch-300 underline">Got it</button>
      </div>}
    </div>}
  </>;
}
