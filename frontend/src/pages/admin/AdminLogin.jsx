import { useState } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { postLoginTarget, showToast } from '../../utils/helpers';

export default function AdminLogin() {
  const [form, setForm] = useState({ email: '', password: '' });
  const [loading, setLoading] = useState(false);
  const [formError, setFormError] = useState('');
  const { login, logout } = useAuth();
  const nav = useNavigate();
  const loc = useLocation();

  const submit = async (e) => {
    e.preventDefault();
    if (!e.target.checkValidity()) { e.target.classList.add('was-validated'); return; }
    setLoading(true);
    setFormError('');
    try {
      const user = await login(form.email, form.password);
      if (user.role !== 'ADMIN') {
        await logout();
        const msg = 'This login is for administrators only';
        setFormError(msg); showToast(msg, true);
        return;
      }
      nav(postLoginTarget(user, loc.state?.from), { replace: true });
    } catch (err) {
      const msg = err.code === 'ACCOUNT_BLOCKED'
        ? 'This account has been blocked.'
        : err.message || 'Login failed. Please try again.';
      setFormError(msg); showToast(msg, true);
    } finally { setLoading(false); }
  };

  return (
    <div className="auth-wrap" style={{ background: 'var(--ink)' }}>
      <div className="auth-bg-orb" style={{ width: 300, height: 300, top: -80, left: -60 }}></div>
      <div className="auth-bg-orb" style={{ width: 200, height: 200, bottom: -40, right: '8%' }}></div>
      <div className="auth-card">
        <div className="text-center mb-3">
          <span className="cat-icon mx-auto" style={{ marginBottom: '1rem' }}><i className="bi bi-shield-lock-fill" aria-hidden="true"></i></span>
        </div>
        <h3 className="text-center mb-1">Admin Console</h3>
        <p className="text-center text-muted small mb-4">Administrators only.</p>
        {formError && <div className="alert alert-danger py-2 small" role="alert">{formError}</div>}
        <form onSubmit={submit} noValidate>
          <div className="mb-3">
            <label htmlFor="admin-email" className="form-label small fw-semibold">Admin Email</label>
            <input id="admin-email" type="email" autoComplete="username" className="form-control" placeholder="Admin email" required
              value={form.email} onChange={e => setForm({ ...form, email: e.target.value })} />
            <div className="invalid-feedback">Enter a valid admin email.</div>
          </div>
          <div className="mb-3">
            <label htmlFor="admin-password" className="form-label small fw-semibold">Password</label>
            <input id="admin-password" type="password" autoComplete="current-password" className="form-control" placeholder="Enter admin password" required
              value={form.password} onChange={e => setForm({ ...form, password: e.target.value })} />
            <div className="invalid-feedback">Enter your password.</div>
          </div>
          <button type="submit" className="btn btn-primary w-100 btn-lg" disabled={loading}>
            {loading ? <><span className="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Authenticating...</> : 'Sign In to Dashboard'}
          </button>
        </form>
        <p className="text-center small text-muted mt-4 mb-0">
          <Link to="/" className="text-violet fw-semibold"><i className="bi bi-arrow-left me-1" aria-hidden="true"></i>Back to Store</Link>
        </p>
      </div>
    </div>
  );
}
