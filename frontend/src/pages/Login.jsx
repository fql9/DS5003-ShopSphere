import { useState } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { postLoginTarget, showToast } from '../utils/helpers';

export default function Login() {
  const [form, setForm]     = useState({ email: '', password: '' });
  const [showPw, setShowPw] = useState(false);
  const [loading, setLoading] = useState(false);
  const [formError, setFormError] = useState('');
  const { login } = useAuth();
  const nav = useNavigate();
  const loc = useLocation();

  const submit = async (e) => {
    e.preventDefault();
    if (!e.target.checkValidity()) { e.target.classList.add('was-validated'); return; }
    setLoading(true);
    setFormError('');
    try {
      const user = await login(form.email, form.password);
      nav(postLoginTarget(user, loc.state?.from), { replace: true });
    } catch (err) {
      const msg = err.code === 'ACCOUNT_BLOCKED'
        ? 'Your account has been blocked. Please contact the store administrator.'
        : err.code === 'INVALID_CREDENTIALS'
          ? 'Invalid email or password.'
          : err.message || 'Login failed. Please try again.';
      setFormError(msg);
      showToast(msg, true);
    } finally { setLoading(false); }
  };

  return (
    <div className="auth-wrap">
      <div className="auth-bg-orb" style={{ width: 300, height: 300, top: -80, right: -60 }}></div>
      <div className="auth-bg-orb" style={{ width: 180, height: 180, bottom: -30, left: '8%' }}></div>
      <div className="auth-card">
        <Link to="/" className="brand-logo justify-content-center d-flex mb-3">
          <i className="bi bi-bag-check-fill text-violet" aria-hidden="true"></i>&nbsp;ShopSphere
        </Link>
        <h3 className="text-center mb-1">Welcome back</h3>
        <p className="text-center text-muted small mb-4">Log in to continue shopping.</p>

        {formError && <div className="alert alert-danger py-2 small" role="alert">{formError}</div>}

        <form onSubmit={submit} noValidate>
          <div className="mb-3">
            <label htmlFor="login-email" className="form-label small fw-semibold">Email Address</label>
            <input id="login-email" type="email" autoComplete="email" className="form-control" placeholder="you@example.com" required
              value={form.email} onChange={e => setForm({ ...form, email: e.target.value })} />
            <div className="invalid-feedback">Enter a valid email address.</div>
          </div>
          <div className="mb-3">
            <label htmlFor="login-password" className="form-label small fw-semibold">Password</label>
            <div className="position-relative">
              <input id="login-password" type={showPw ? 'text' : 'password'} autoComplete="current-password" className="form-control"
                placeholder="Enter your password" required
                value={form.password} onChange={e => setForm({ ...form, password: e.target.value })} />
              <button type="button" className="btn btn-link position-absolute p-0 border-0"
                style={{ right: 14, top: 9, color: 'var(--slate-light)' }}
                aria-label={showPw ? 'Hide password' : 'Show password'} aria-pressed={showPw}
                onClick={() => setShowPw(!showPw)}>
                <i className={`bi ${showPw ? 'bi-eye-slash' : 'bi-eye'}`} aria-hidden="true"></i>
              </button>
            </div>
            <div className="invalid-feedback">Enter your password.</div>
          </div>
          <button type="submit" className="btn btn-primary w-100 btn-lg" disabled={loading}>
            {loading
              ? <><span className="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Logging in...</>
              : 'Log In'}
          </button>
          <p className="text-center small text-muted mt-3 mb-0">
            Password reset and social sign-in are not available in this course demo.
          </p>
        </form>
        <p className="text-center small text-muted mt-4 mb-0">
          New to ShopSphere?{' '}
          <Link to="/register" className="text-violet fw-semibold">Create an account</Link>
        </p>
      </div>
    </div>
  );
}
