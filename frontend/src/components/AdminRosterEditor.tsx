import { useEffect, useState, type FormEvent } from 'react';
import { Users, Save } from 'lucide-react';
import { apiFetch } from '../api/client';

interface Roster { homeBatting: string[]; homeBowling: string[]; awayBatting: string[]; awayBowling: string[] }
interface PlayerProfile { name: string; photoUrl: string | null; careerMatches: number | null; careerRuns: number | null; careerWickets: number | null; careerCatches: number | null }
const parseNames = (value: string) => value.split(/[\n,]/).map(name => name.trim()).filter(Boolean);
const printNames = (names: string[]) => names.join('\n');

export function AdminRosterEditor() {
  const [roster, setRoster] = useState<Roster | null>(null);
  const [homeBatting, setHomeBatting] = useState('');
  const [homeBowling, setHomeBowling] = useState('');
  const [awayBatting, setAwayBatting] = useState('');
  const [awayBowling, setAwayBowling] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [profileName, setProfileName] = useState('');
  const [profile, setProfile] = useState<PlayerProfile | null>(null);
  const [profileBusy, setProfileBusy] = useState(false);

  const apply = (value: Roster) => {
    setRoster(value); setHomeBatting(printNames(value.homeBatting)); setHomeBowling(printNames(value.homeBowling));
    setAwayBatting(printNames(value.awayBatting)); setAwayBowling(printNames(value.awayBowling));
    const names = [...value.homeBatting, ...value.awayBatting];
    if (!profileName && names.length) setProfileName(names[0]);
  };
  const loadProfile = async (name: string) => {
    if (!name) return;
    try { setProfile(await apiFetch<PlayerProfile>(`/admin/matches/demo/player-profile?name=${encodeURIComponent(name)}`)); }
    catch { setProfile(null); }
  };
  useEffect(() => {
    const controller = new AbortController();
    void apiFetch<Roster>('/admin/matches/demo/roster', { signal: controller.signal }).then(apply)
      .catch(reason => { if (!controller.signal.aborted) setError(reason instanceof Error ? reason.message : 'Roster could not load.'); });
    return () => controller.abort();
  }, []);
  useEffect(() => { if (profileName) void loadProfile(profileName); }, [profileName]);

  const save = async (event: FormEvent) => {
    event.preventDefault();
    if (busy) return;
    const request = {
      homeBatting: parseNames(homeBatting), homeBowling: parseNames(homeBowling),
      awayBatting: parseNames(awayBatting), awayBowling: parseNames(awayBowling),
    };
    if (request.homeBatting.length !== 11 || request.awayBatting.length !== 11
        || request.homeBowling.length !== 5 || request.awayBowling.length !== 5) {
      setError('Enter exactly 11 batters and 5 bowling-order names for each team.'); return;
    }
    setBusy(true); setError(''); setNotice('');
    try {
      const saved = await apiFetch<Roster>('/admin/matches/demo/roster', { method: 'PUT', body: request });
      apply(saved); setNotice('Team rosters saved. New scorecard entries will use these names.');
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Roster could not be saved.'); }
    finally { setBusy(false); }
  };

  const saveProfile = async (event: FormEvent) => {
    event.preventDefault(); if (!profile || profileBusy) return;
    setProfileBusy(true); setError(''); setNotice('');
    try {
      const saved = await apiFetch<PlayerProfile>('/admin/matches/demo/player-profile', { method: 'PUT', body: profile });
      setProfile(saved); setNotice(`Profile details saved for ${saved.name}.`);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Profile could not be saved.'); }
    finally { setProfileBusy(false); }
  };

  return <details className="surface mt-5 min-w-0 p-4 sm:p-8">
    <summary className="flex cursor-pointer list-none items-center gap-2 font-display text-xl font-bold uppercase text-white sm:text-2xl"><Users size={20} className="shrink-0 text-pitch-400" /> Team and player setup</summary>
    <p className="mt-3 text-sm text-slate-400">Add the real batting order and five bowlers for each side. One name per line; bowling order must be players from that team.</p>
    {!roster && !error && <p role="status" className="mt-3 text-sm text-slate-400">Loading team setup…</p>}
    {roster && <form onSubmit={save} className="mt-4 grid gap-4 lg:grid-cols-2">
      <label className="field-label">Home side batting order
        <textarea className="input mt-2 min-h-64 resize-y" value={homeBatting} onChange={event => setHomeBatting(event.target.value)} required />
      </label>
      <label className="field-label">Home side bowling order (5)
        <textarea className="input mt-2 min-h-32 resize-y" value={homeBowling} onChange={event => setHomeBowling(event.target.value)} required />
      </label>
      <label className="field-label">Away side batting order
        <textarea className="input mt-2 min-h-64 resize-y" value={awayBatting} onChange={event => setAwayBatting(event.target.value)} required />
      </label>
      <label className="field-label">Away side bowling order (5)
        <textarea className="input mt-2 min-h-32 resize-y" value={awayBowling} onChange={event => setAwayBowling(event.target.value)} required />
      </label>
      <button className="btn-primary min-h-11 w-full lg:col-span-2" type="submit" disabled={busy}><Save size={16} />{busy ? 'Saving teams…' : 'Save team setup'}</button>
    </form>}
    {roster && <form onSubmit={saveProfile} className="mt-8 border-t border-white/10 pt-6">
      <h3 className="font-display text-lg font-bold uppercase text-white">Player profile details</h3>
      <p className="mt-1 text-sm text-slate-400">Add a verified HTTPS photo and career figures. Empty fields stay marked as not added on the public profile.</p>
      <label className="field-label mt-4 block">Player
        <select className="input mt-2" value={profileName} onChange={event => setProfileName(event.target.value)}>
          {[...roster.homeBatting, ...roster.awayBatting].map(name => <option key={name} value={name}>{name}</option>)}
        </select>
      </label>
      {profile && <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        <label className="field-label sm:col-span-2 lg:col-span-3">Photo URL (HTTPS)
          <input className="input mt-2" type="url" value={profile.photoUrl ?? ''} onChange={event => setProfile({ ...profile, photoUrl: event.target.value || null })} placeholder="https://…" />
        </label>
        {([['careerMatches', 'Matches played'], ['careerRuns', 'Career runs'], ['careerWickets', 'Career wickets'], ['careerCatches', 'Career catches']] as const).map(([key, label]) =>
          <label key={key} className="field-label">{label}
            <input className="input mt-2" type="number" min="0" value={profile[key] ?? ''} onChange={event => setProfile({ ...profile, [key]: event.target.value === '' ? null : Number(event.target.value) })} />
          </label>)}
        <button className="btn-primary min-h-11 sm:col-span-2 lg:col-span-3" type="submit" disabled={profileBusy}><Save size={16} />{profileBusy ? 'Saving profile…' : 'Save player profile'}</button>
      </div>}
    </form>}
    {notice && <p role="status" className="mt-3 text-sm text-pitch-200">{notice}</p>}
    {error && <p role="alert" className="mt-3 text-sm text-amber-300">{error}</p>}
  </details>;
}

