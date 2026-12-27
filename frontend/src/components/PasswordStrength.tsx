interface PasswordStrengthProps {
  password: string;
}

export function getPasswordScore(password: string): number {
  let score = 0;
  if (password.length >= 8) score++;
  if (/[a-z]/.test(password) && /[A-Z]/.test(password)) score++;
  if (/\d/.test(password)) score++;
  if (/[^A-Za-z0-9]/.test(password) || password.length >= 12) score++;
  return score;
}

const LABELS = ['Too weak', 'Weak', 'Fair', 'Strong', 'Very strong'];

export function PasswordStrength({ password }: PasswordStrengthProps) {
  if (!password) return null;
  const score = getPasswordScore(password);

  return (
    <div className="strength-wrap" aria-live="polite">
      <div className="strength-bars">
        {[1, 2, 3, 4].map((bar) => (
          <div
            key={bar}
            className={`strength-bar ${score >= bar ? `filled level-${score}` : ''}`}
          />
        ))}
      </div>
      <span className="strength-label">Strength: {LABELS[score]}</span>
    </div>
  );
}
