import { useMemo, useState, type FormEvent } from 'react';
import { AtSign, Eye, EyeOff, Info, Lock, Mail, User } from 'lucide-react';
import { AuthLink, AuthShell } from '../components/AuthShell';

interface FormState {
  fullName: string;
  username: string;
  email: string;
  password: string;
  confirmPassword: string;
  acceptTerms: boolean;
}

type FormErrors = Partial<Record<keyof FormState, string>>;

const INITIAL: FormState = {
  fullName: '',
  username: '',
  email: '',
  password: '',
  confirmPassword: '',
  acceptTerms: false,
};

/** Simple 0–4 password strength meter. */
function passwordStrength(password: string): { score: number; label: string; color: string } {
  let score = 0;
  if (password.length >= 8) score++;
  if (/[a-z]/.test(password) && /[A-Z]/.test(password)) score++;
  if (/\d/.test(password)) score++;
  if (/[^A-Za-z0-9]/.test(password)) score++;

  const meta = [
    { label: 'Too short', color: 'bg-slate-600' },
    { label: 'Weak', color: 'bg-ball-red' },
    { label: 'Fair', color: 'bg-flood-gold' },
    { label: 'Good', color: 'bg-pitch-400' },
    { label: 'Strong', color: 'bg-pitch-300' },
  ][score];

  return { score, ...meta };
}

export function Signup() {
  const [form, setForm] = useState<FormState>(INITIAL);
  const [errors, setErrors] = useState<FormErrors>({});
  const [showPassword, setShowPassword] = useState(false);
  const [submitted, setSubmitted] = useState(false);

  const strength = useMemo(() => passwordStrength(form.password), [form.password]);

  const update = <K extends keyof FormState>(key: K, value: FormState[K]) => {
    setForm((prev) => ({ ...prev, [key]: value }));
    setErrors((prev) => ({ ...prev, [key]: undefined }));
    setSubmitted(false);
  };

  const validate = (): FormErrors => {
    const next: FormErrors = {};

    if (!form.fullName.trim()) next.fullName = 'Please tell us your name.';
    else if (form.fullName.trim().length < 2) next.fullName = 'Name must be at least 2 characters.';

    if (!form.username.trim()) next.username = 'Choose a username.';
    else if (!/^[a-zA-Z0-9_]{3,20}$/.test(form.username.trim()))
      next.username = '3–20 characters: letters, numbers and underscores only.';

    if (!form.email.trim()) next.email = 'Email is required.';
    else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) next.email = 'Enter a valid email address.';

    if (!form.password) next.password = 'Create a password.';
    else if (form.password.length < 8) next.password = 'Use at least 8 characters.';
    else if (!/(?=.*[a-zA-Z])(?=.*\d)/.test(form.password)) next.password = 'Include at least one letter and one number.';

    if (!form.confirmPassword) next.confirmPassword = 'Confirm your password.';
    else if (form.confirmPassword !== form.password) next.confirmPassword = 'Passwords do not match.';

    if (!form.acceptTerms) next.acceptTerms = 'Please accept the terms to continue.';

    return next;
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const next = validate();
    setErrors(next);
    setSubmitted(Object.keys(next).length === 0);
  };

  const inputClass = (hasError?: string) => `input !pl-11 ${hasError ? '!border-red-400/60' : ''}`;

  return (
    <AuthShell
      title="Join the buzz"
      subtitle="Create your free Krickbuzz account and be ready for the first ball."
      footer={
        <>
          Already have an account? <AuthLink to="/login">Log in</AuthLink>
        </>
      }
    >
      {/* Phase 1 has no auth API yet — be upfront about it instead of pretending. */}
      <div className="mb-6 flex items-start gap-3 rounded-xl border border-flood-gold/25 bg-flood-gold/10 px-4 py-3 text-sm text-amber-100">
        <Info className="mt-0.5 h-4 w-4 shrink-0 text-flood-gold" />
        <p>
          <span className="font-semibold">Phase 1 preview.</span> Registration is not wired up yet — accounts launch in
          Phase 2. The form below is the finished interface, ready to connect.
        </p>
      </div>

      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        <div>
          <label htmlFor="signup-name" className="field-label">
            Full name
          </label>
          <div className="relative">
            <User className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-slate-500" />
            <input
              id="signup-name"
              type="text"
              autoComplete="name"
              placeholder="Rohit Sharma"
              className={inputClass(errors.fullName)}
              value={form.fullName}
              onChange={(e) => update('fullName', e.target.value)}
              aria-invalid={Boolean(errors.fullName)}
            />
          </div>
          {errors.fullName && <p className="mt-1.5 text-xs text-red-300">{errors.fullName}</p>}
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="signup-username" className="field-label">
              Username
            </label>
            <div className="relative">
              <AtSign className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-slate-500" />
              <input
                id="signup-username"
                type="text"
                autoComplete="username"
                placeholder="cricketfan_07"
                className={inputClass(errors.username)}
                value={form.username}
                onChange={(e) => update('username', e.target.value.replace(/\s/g, ''))}
                aria-invalid={Boolean(errors.username)}
              />
            </div>
            {errors.username && <p className="mt-1.5 text-xs text-red-300">{errors.username}</p>}
          </div>

          <div>
            <label htmlFor="signup-email" className="field-label">
              Email address
            </label>
            <div className="relative">
              <Mail className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-slate-500" />
              <input
                id="signup-email"
                type="email"
                autoComplete="email"
                placeholder="you@example.com"
                className={inputClass(errors.email)}
                value={form.email}
                onChange={(e) => update('email', e.target.value)}
                aria-invalid={Boolean(errors.email)}
              />
            </div>
            {errors.email && <p className="mt-1.5 text-xs text-red-300">{errors.email}</p>}
          </div>
        </div>

        <div>
          <label htmlFor="signup-password" className="field-label">
            Password
          </label>
          <div className="relative">
            <Lock className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-slate-500" />
            <input
              id="signup-password"
              type={showPassword ? 'text' : 'password'}
              autoComplete="new-password"
              placeholder="At least 8 characters"
              className={`${inputClass(errors.password)} !pr-11`}
              value={form.password}
              onChange={(e) => update('password', e.target.value)}
              aria-invalid={Boolean(errors.password)}
            />
            <button
              type="button"
              onClick={() => setShowPassword((v) => !v)}
              className="absolute right-3.5 top-1/2 -translate-y-1/2 text-slate-500 transition hover:text-slate-200"
              aria-label={showPassword ? 'Hide password' : 'Show password'}
            >
              {showPassword ? <EyeOff className="h-4.5 w-4.5" /> : <Eye className="h-4.5 w-4.5" />}
            </button>
          </div>

          {form.password && (
            <div className="mt-2 flex items-center gap-3">
              <div className="flex flex-1 gap-1.5" aria-hidden="true">
                {[1, 2, 3, 4].map((step) => (
                  <span
                    key={step}
                    className={`h-1.5 flex-1 rounded-full transition ${step <= strength.score ? strength.color : 'bg-white/10'}`}
                  />
                ))}
              </div>
              <span className="w-16 text-right text-xs font-medium text-slate-400">{strength.label}</span>
            </div>
          )}
          {errors.password && <p className="mt-1.5 text-xs text-red-300">{errors.password}</p>}
        </div>

        <div>
          <label htmlFor="signup-confirm" className="field-label">
            Confirm password
          </label>
          <div className="relative">
            <Lock className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-slate-500" />
            <input
              id="signup-confirm"
              type={showPassword ? 'text' : 'password'}
              autoComplete="new-password"
              placeholder="Repeat your password"
              className={inputClass(errors.confirmPassword)}
              value={form.confirmPassword}
              onChange={(e) => update('confirmPassword', e.target.value)}
              aria-invalid={Boolean(errors.confirmPassword)}
            />
          </div>
          {errors.confirmPassword && <p className="mt-1.5 text-xs text-red-300">{errors.confirmPassword}</p>}
        </div>

        <div>
          <label className="flex cursor-pointer items-start gap-2.5 text-sm text-slate-300">
            <input
              type="checkbox"
              className="mt-0.5 h-4 w-4 rounded border-white/20 bg-night-900 accent-pitch-500"
              checked={form.acceptTerms}
              onChange={(e) => update('acceptTerms', e.target.checked)}
              aria-invalid={Boolean(errors.acceptTerms)}
            />
            <span>
              I agree to the <span className="font-semibold text-pitch-300">Terms of Service</span> and{' '}
              <span className="font-semibold text-pitch-300">Privacy Policy</span>.
            </span>
          </label>
          {errors.acceptTerms && <p className="mt-1.5 text-xs text-red-300">{errors.acceptTerms}</p>}
        </div>

        <button type="submit" className="btn-primary w-full !py-3.5 !text-base">
          Create account
        </button>

        {submitted && (
          <p role="status" className="rounded-xl border border-pitch-400/25 bg-pitch-400/10 px-4 py-3 text-center text-sm text-pitch-100">
            Form looks great — sign-up goes live with accounts in Phase 2. Nothing was sent.
          </p>
        )}
      </form>
    </AuthShell>
  );
}
