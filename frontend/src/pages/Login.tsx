import { useState, type FormEvent } from 'react';
import { Eye, EyeOff, Info, Lock, Mail } from 'lucide-react';
import { AuthLink, AuthShell } from '../components/AuthShell';

export function Login() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [errors, setErrors] = useState<{ email?: string; password?: string }>({});
  const [submitted, setSubmitted] = useState(false);

  const validate = () => {
    const next: { email?: string; password?: string } = {};
    if (!email.trim()) next.email = 'Email is required.';
    else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) next.email = 'Enter a valid email address.';
    if (!password) next.password = 'Password is required.';
    return next;
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const next = validate();
    setErrors(next);
    setSubmitted(Object.keys(next).length === 0);
  };

  return (
    <AuthShell
      title="Welcome back"
      subtitle="Log in to your Krickbuzz account and get back to the action."
      footer={
        <>
          New to Krickbuzz? <AuthLink to="/signup">Create an account</AuthLink>
        </>
      }
    >
      {/* Phase 1 has no auth API yet — be upfront about it instead of pretending. */}
      <div className="mb-6 flex items-start gap-3 rounded-xl border border-flood-gold/25 bg-flood-gold/10 px-4 py-3 text-sm text-amber-100">
        <Info className="mt-0.5 h-4 w-4 shrink-0 text-flood-gold" />
        <p>
          <span className="font-semibold">Phase 1 preview.</span> Account login is not wired up yet — authentication
          arrives in Phase 2. The form below is the finished interface, ready to connect.
        </p>
      </div>

      <form onSubmit={handleSubmit} noValidate className="space-y-5">
        <div>
          <label htmlFor="login-email" className="field-label">
            Email address
          </label>
          <div className="relative">
            <Mail className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-slate-500" />
            <input
              id="login-email"
              type="email"
              autoComplete="email"
              placeholder="you@example.com"
              className="input !pl-11"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              aria-invalid={Boolean(errors.email)}
              aria-describedby={errors.email ? 'login-email-error' : undefined}
            />
          </div>
          {errors.email && (
            <p id="login-email-error" className="mt-1.5 text-xs text-red-300">
              {errors.email}
            </p>
          )}
        </div>

        <div>
          <div className="flex items-center justify-between">
            <label htmlFor="login-password" className="field-label">
              Password
            </label>
            <button
              type="button"
              className="mb-1.5 text-xs font-medium text-pitch-300 transition hover:text-pitch-200"
              onClick={() => alert('Password reset will be available once accounts launch in Phase 2.')}
            >
              Forgot password?
            </button>
          </div>
          <div className="relative">
            <Lock className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-slate-500" />
            <input
              id="login-password"
              type={showPassword ? 'text' : 'password'}
              autoComplete="current-password"
              placeholder="Enter your password"
              className="input !px-11"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              aria-invalid={Boolean(errors.password)}
              aria-describedby={errors.password ? 'login-password-error' : undefined}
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
          {errors.password && (
            <p id="login-password-error" className="mt-1.5 text-xs text-red-300">
              {errors.password}
            </p>
          )}
        </div>

        <label className="flex cursor-pointer items-center gap-2.5 text-sm text-slate-300">
          <input
            type="checkbox"
            className="h-4 w-4 rounded border-white/20 bg-night-900 accent-pitch-500"
            defaultChecked
          />
          Keep me signed in on this device
        </label>

        <button type="submit" className="btn-primary w-full !py-3.5 !text-base">
          Log in
        </button>

        {submitted && (
          <p role="status" className="rounded-xl border border-pitch-400/25 bg-pitch-400/10 px-4 py-3 text-center text-sm text-pitch-100">
            Looks good — login goes live with accounts in Phase 2. Nothing was sent.
          </p>
        )}
      </form>
    </AuthShell>
  );
}
