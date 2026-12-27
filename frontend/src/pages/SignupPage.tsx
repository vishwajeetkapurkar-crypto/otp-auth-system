import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ApiError, authApi } from '../api/client';
import { OtpInput } from '../components/OtpInput';
import { PasswordStrength } from '../components/PasswordStrength';
import { useAuth } from '../context/AuthContext';
import type { RequestOtpResponse } from '../types/auth';

type Step = 'DETAILS' | 'VERIFY_OTP';

function formatCountdown(totalSeconds: number): string {
  const s = Math.max(0, totalSeconds);
  const mins = Math.floor(s / 60);
  const secs = s % 60;
  return `${mins}:${secs.toString().padStart(2, '0')}`;
}

export function SignupPage() {
  const navigate = useNavigate();
  const { setSession } = useAuth();

  const [step, setStep] = useState<Step>('DETAILS');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);

  const [challenge, setChallenge] = useState<RequestOtpResponse | null>(null);
  const [otp, setOtp] = useState('');
  const [expiryLeft, setExpiryLeft] = useState(0);
  const [cooldownLeft, setCooldownLeft] = useState(0);

  const [loading, setLoading] = useState(false);
  const [resending, setResending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);

  useEffect(() => {
    if (step !== 'VERIFY_OTP') return;
    if (expiryLeft <= 0 && cooldownLeft <= 0) return;

    const timer = window.setInterval(() => {
      setExpiryLeft((prev) => (prev > 0 ? prev - 1 : 0));
      setCooldownLeft((prev) => (prev > 0 ? prev - 1 : 0));
    }, 1000);

    return () => window.clearInterval(timer);
  }, [step, expiryLeft, cooldownLeft]);

  const validateDetails = (): string | null => {
    const trimmed = email.trim();
    if (!trimmed) {
      return 'Please enter your email address.';
    }
    if (!/^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/.test(trimmed)) {
      return 'Please enter a valid email address.';
    }
    if (password.length < 8) {
      return 'Password must be at least 8 characters long.';
    }
    if (!/(?=.*[a-z])(?=.*[A-Z])(?=.*\d)/.test(password)) {
      return 'Password must include uppercase, lowercase, and at least one number.';
    }
    if (password !== confirmPassword) {
      return 'Password and confirm password do not match.';
    }
    return null;
  };

  const handleRequestOtp = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setInfo(null);

    const validationError = validateDetails();
    if (validationError) {
      setError(validationError);
      return;
    }

    setLoading(true);
    try {
      const res = await authApi.requestSignupOtp({
        email: email.trim(),
        password,
        confirmPassword,
      });
      setChallenge(res);
      setOtp('');
      setExpiryLeft(res.expiresInSeconds);
      setCooldownLeft(res.resendCooldownSeconds);
      setInfo(res.message);
      setStep('VERIFY_OTP');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to send verification code.');
    } finally {
      setLoading(false);
    }
  };

  const handleVerifyOtp = async (e: FormEvent) => {
    e.preventDefault();
    if (!challenge) return;
    setError(null);
    setInfo(null);

    if (otp.length !== 6) {
      setError('Please enter the complete 6-digit verification code.');
      return;
    }

    setLoading(true);
    try {
      const auth = await authApi.verifySignupOtp({
        challengeId: challenge.challengeId,
        otp,
      });
      setSession(auth);
      navigate('/home', { replace: true });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Verification failed.');
      setOtp('');
    } finally {
      setLoading(false);
    }
  };

  const handleResendOtp = async () => {
    if (!challenge || cooldownLeft > 0) return;
    setError(null);
    setInfo(null);
    setResending(true);
    try {
      const res = await authApi.resendSignupOtp(challenge.challengeId);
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

  const passwordMismatch = Boolean(confirmPassword) && password !== confirmPassword;

  return (
    <main className="page-shell">
      <section className="auth-card" aria-live="polite">
        <div className="brand-badge">Email OTP Auth</div>

        {step === 'DETAILS' ? (
          <>
            <h1 className="card-title">Create your account</h1>
            <p className="card-subtitle">
              We&apos;ll send a 6-digit verification code to your email to finish sign up.
            </p>

            {error && <div className="alert alert-error">{error}</div>}

            <form onSubmit={handleRequestOtp} noValidate>
              <div className="form-group">
                <label className="form-label" htmlFor="email">
                  Email address
                </label>
                <input
                  id="email"
                  type="email"
                  className="form-input"
                  placeholder="you@example.com"
                  autoComplete="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  required
                />
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="password">
                  Set password
                </label>
                <div className="input-wrap">
                  <input
                    id="password"
                    type={showPassword ? 'text' : 'password'}
                    className="form-input has-toggle"
                    placeholder="Min. 8 chars, upper, lower & number"
                    autoComplete="new-password"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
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
                <PasswordStrength password={password} />
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="confirmPassword">
                  Confirm password
                </label>
                <input
                  id="confirmPassword"
                  type={showPassword ? 'text' : 'password'}
                  className="form-input"
                  placeholder="Re-enter your password"
                  autoComplete="new-password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  required
                />
                {passwordMismatch && (
                  <p className="field-error">Passwords do not match.</p>
                )}
              </div>

              <button type="submit" className="btn-primary" disabled={loading}>
                {loading ? 'Sending OTP...' : 'Send Verification Code'}
              </button>
            </form>

            <div className="card-footer">
              Already have an account? <Link to="/login">Sign in</Link>
            </div>
          </>
        ) : (
          <>
            <h1 className="card-title">Verify your email</h1>
            <p className="card-subtitle">
              Enter the 6-digit code sent to <strong>{challenge?.maskedEmail}</strong>.
            </p>

            {info && <div className="alert alert-info">{info}</div>}
            {error && <div className="alert alert-error">{error}</div>}

            <form onSubmit={handleVerifyOtp}>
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

              <button
                type="submit"
                className="btn-primary"
                disabled={loading || otp.length !== 6 || expiryLeft === 0}
              >
                {loading ? 'Verifying...' : 'Verify & Create Account'}
              </button>
            </form>

            <div className="otp-actions">
              <button
                type="button"
                className="link-btn"
                onClick={() => {
                  setStep('DETAILS');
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
                onClick={handleResendOtp}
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
      </section>
    </main>
  );
}
