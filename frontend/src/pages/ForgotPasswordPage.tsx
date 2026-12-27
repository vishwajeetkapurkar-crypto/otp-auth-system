import { useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { ApiError, authApi } from '../api/client';
import { OtpInput } from '../components/OtpInput';
import { PasswordStrength } from '../components/PasswordStrength';
import type { RequestOtpResponse } from '../types/auth';

type Step = 'REQUEST' | 'RESET' | 'DONE';

function formatCountdown(totalSeconds: number): string {
  const s = Math.max(0, totalSeconds);
  const mins = Math.floor(s / 60);
  const secs = s % 60;
  return `${mins}:${secs.toString().padStart(2, '0')}`;
}

export function ForgotPasswordPage() {
  const [step, setStep] = useState<Step>('REQUEST');
  const [email, setEmail] = useState('');
  const [challenge, setChallenge] = useState<RequestOtpResponse | null>(null);
  const [otp, setOtp] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);

  const [expiryLeft, setExpiryLeft] = useState(0);
  const [cooldownLeft, setCooldownLeft] = useState(0);
  const [loading, setLoading] = useState(false);
  const [resending, setResending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);

  useEffect(() => {
    if (step !== 'RESET') return;
    if (expiryLeft <= 0 && cooldownLeft <= 0) return;

    const timer = window.setInterval(() => {
      setExpiryLeft((prev) => (prev > 0 ? prev - 1 : 0));
      setCooldownLeft((prev) => (prev > 0 ? prev - 1 : 0));
    }, 1000);

    return () => window.clearInterval(timer);
  }, [step, expiryLeft, cooldownLeft]);

  const handleRequestOtp = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setInfo(null);

    const trimmed = email.trim();
    if (!/^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/.test(trimmed)) {
      setError('Please enter a valid email address.');
      return;
    }

    setLoading(true);
    try {
      const res = await authApi.requestPasswordResetOtp(trimmed);
      setChallenge(res);
      setOtp('');
      setExpiryLeft(res.expiresInSeconds);
      setCooldownLeft(res.resendCooldownSeconds);
      setInfo(res.message);
      setStep('RESET');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to request reset code.');
    } finally {
      setLoading(false);
    }
  };

  const handleConfirmReset = async (e: FormEvent) => {
    e.preventDefault();
    if (!challenge) return;
    setError(null);
    setInfo(null);

    if (otp.length !== 6) {
      setError('Please enter the complete 6-digit verification code.');
      return;
    }
    if (newPassword.length < 8) {
      setError('Password must be at least 8 characters long.');
      return;
    }
    if (!/(?=.*[a-z])(?=.*[A-Z])(?=.*\d)/.test(newPassword)) {
      setError('Password must include uppercase, lowercase, and at least one number.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('Password and confirm password do not match.');
      return;
    }

    setLoading(true);
    try {
      const res = await authApi.confirmPasswordReset({
        challengeId: challenge.challengeId,
        otp,
        newPassword,
        confirmPassword,
      });
      setInfo(res.message);
      setStep('DONE');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not reset password.');
    } finally {
      setLoading(false);
    }
  };

  const handleResend = async () => {
    if (!challenge || cooldownLeft > 0) return;
    setError(null);
    setInfo(null);
    setResending(true);
    try {
      const res = await authApi.resendPasswordResetOtp(challenge.challengeId);
      setChallenge(res);
      setOtp('');
      setExpiryLeft(res.expiresInSeconds);
      setCooldownLeft(res.resendCooldownSeconds);
      setInfo(res.message);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not resend OTP.');
    } finally {
      setResending(false);
    }
  };

  const passwordMismatch = Boolean(confirmPassword) && newPassword !== confirmPassword;

  return (
    <main className="page-shell">
      <section className="auth-card" aria-live="polite">
        <div className="brand-badge">Password Reset</div>

        {step === 'REQUEST' && (
          <>
            <h1 className="card-title">Forgot your password?</h1>
            <p className="card-subtitle">
              Enter your account email and we&apos;ll send you a 6-digit OTP to set a new password.
            </p>

            {error && <div className="alert alert-error">{error}</div>}

            <form onSubmit={handleRequestOtp} noValidate>
              <div className="form-group">
                <label className="form-label" htmlFor="resetEmail">
                  Email address
                </label>
                <input
                  id="resetEmail"
                  type="email"
                  className="form-input"
                  placeholder="you@example.com"
                  autoComplete="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  required
                />
              </div>

              <button type="submit" className="btn-primary" disabled={loading}>
                {loading ? 'Sending code...' : 'Send Reset Code'}
              </button>
            </form>

            <div className="card-footer">
              Remembered your password? <Link to="/login">Back to Sign in</Link>
            </div>
          </>
        )}

        {step === 'RESET' && (
          <>
            <h1 className="card-title">Set a new password</h1>
            <p className="card-subtitle">
              Enter the 6-digit code sent to <strong>{challenge?.maskedEmail}</strong> and choose your new password.
            </p>

            {info && <div className="alert alert-info">{info}</div>}
            {error && <div className="alert alert-error">{error}</div>}

            <form onSubmit={handleConfirmReset} noValidate>
              <OtpInput
                value={otp}
                onChange={setOtp}
                disabled={loading || expiryLeft === 0}
              />

              <div className="otp-meta">
                <span>
                  {expiryLeft > 0
                    ? `Expires in ${formatCountdown(expiryLeft)}`
                    : 'Code expired — please resend'}
                </span>
                <span>Up to {challenge?.maxAttempts ?? 5} attempts</span>
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="newPassword">
                  New password
                </label>
                <div className="input-wrap">
                  <input
                    id="newPassword"
                    type={showPassword ? 'text' : 'password'}
                    className="form-input has-toggle"
                    placeholder="Min. 8 chars, upper, lower & number"
                    autoComplete="new-password"
                    value={newPassword}
                    onChange={(e) => setNewPassword(e.target.value)}
                    required
                  />
                  <button
                    type="button"
                    className="toggle-btn"
                    onClick={() => setShowPassword((prev) => !prev)}
                  >
                    {showPassword ? 'Hide' : 'Show'}
                  </button>
                </div>
                <PasswordStrength password={newPassword} />
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="confirmNewPassword">
                  Confirm new password
                </label>
                <input
                  id="confirmNewPassword"
                  type={showPassword ? 'text' : 'password'}
                  className="form-input"
                  placeholder="Re-enter your new password"
                  autoComplete="new-password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  required
                />
                {passwordMismatch && (
                  <p className="field-error">Passwords do not match.</p>
                )}
              </div>

              <button
                type="submit"
                className="btn-primary"
                disabled={loading || otp.length !== 6 || expiryLeft === 0}
              >
                {loading ? 'Updating password...' : 'Reset Password'}
              </button>
            </form>

            <div className="otp-actions">
              <button
                type="button"
                className="link-btn"
                onClick={() => {
                  setStep('REQUEST');
                  setError(null);
                  setInfo(null);
                  setOtp('');
                }}
              >
                ← Change email
              </button>

              <button
                type="button"
                className="link-btn"
                disabled={resending || cooldownLeft > 0}
                onClick={handleResend}
              >
                {resending
                  ? 'Sending...'
                  : cooldownLeft > 0
                    ? `Resend in ${cooldownLeft}s`
                    : 'Resend OTP'}
              </button>
            </div>
          </>
        )}

        {step === 'DONE' && (
          <>
            <h1 className="card-title">Password updated</h1>
            <div className="alert alert-success">
              {info ?? 'Your password has been changed successfully.'}
            </div>
            <Link to="/login" className="btn-primary" style={{ display: 'block', textAlign: 'center', textDecoration: 'none' }}>
              Sign in with new password
            </Link>
          </>
        )}
      </section>
    </main>
  );
}
