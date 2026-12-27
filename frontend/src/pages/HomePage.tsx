import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

/**
 * Post-authentication handoff page.
 * Replace the contents of this component with your main application module.
 */
export function HomePage() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <main className="page-shell">
      <section className="auth-card" style={{ textAlign: 'center' }}>
        <div className="brand-badge">Signed In</div>
        <h1 className="card-title">Welcome</h1>
        <p className="card-subtitle">
          Authentication is complete for <strong>{user?.email}</strong>.
          <br />
          This page is the placeholder where the main application will be built.
        </p>

        <button type="button" className="btn-ghost" onClick={handleLogout}>
          Sign out
        </button>
      </section>
    </main>
  );
}
