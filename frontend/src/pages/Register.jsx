import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { auth, getApiError } from '../services/api';
import { showToast } from '../utils/helpers';

const PW_HINT = 'Use 8+ characters with a number and symbol for a strong password.';

export default function Register() {
  const [form, setForm] = useState({ name: '', email: '', phone: '', password: '', confirm: '' });
  const [showPw, setShowPw] = useState(false);
  const [pwStrength, setPwStrength] = useState({ width: '0%', color: '', label: PW_HINT });
  const [loading, setLoading] = useState(false);
  const [formError, setFormError] = useState('');
  const nav = useNavigate();

  const calcStrength = (v) => {
    let score = 0;
    if (v.length >= 8) score++;
    if (/[0-9]/.test(v)) score++;
    if (/[^A-Za-z0-9]/.test(v)) score++;
    if (/[A-Z]/.test(v)) score++;
    const colors = ['#FF5D73', '#F5A623', '#F5A623', '#1FAA70'];
    const widths = ['25%', '50%', '75%', '100%'];
    const labels = ['Weak password', 'Fair password', 'Good password', 'Strong password'];
    const idx = Math.max(0, score - 1);
    setPwStrength({ width: v ? widths[idx] : '0%', color: colors[idx], label: v ? labels[idx] : PW_HINT });
  };

  const submit = async (e) => {
    e.preventDefault();
    setFormError('');
    if (form.password !== form.confirm) { setFormError('Passwords do not match'); showToast('Passwords do not match', true); return; }
    if (!e.target.checkValidity()) { e.target.classList.add('was-validated'); return; }
    setLoading(true);
    try {
      const payload = { name: form.name.trim(), email: form.email.trim(), password: form.password };
      if (form.phone.trim()) payload.phone = form.phone.trim(); // phone is optional on the backend
      await auth.register(payload);
      showToast('Account created! Please log in.');
      setTimeout(() => nav('/login'), 900);
    } catch (err) {
      const msg = getApiError(err, 'Registration failed').message;
      setFormError(msg);
      showToast(msg, true);
    } finally { setLoading(false); }
  };

  return (
    <div className="auth-wrap">
      <div className="auth-bg-orb" style={{ width: 280, height: 280, top: -60, left: -60 }}></div>
      <div className="auth-bg-orb" style={{ width: 200, height: 200, bottom: -40, right: '5%' }}></div>
      <div className="auth-card">
        <Link to="/" className="brand-logo justify-content-center d-flex mb-3">
          <i className="bi bi-bag-check-fill text-violet" aria-hidden="true"></i>&nbsp;ShopSphere
        </Link>
        <h3 className="text-center mb-1">Create your account</h3>
        <p className="text-center text-muted small mb-4">Join the ShopSphere DS5003 course demo store.</p>

        {formError && <div className="alert alert-danger py-2 small" role="alert">{formError}</div>}

        <form onSubmit={submit} noValidate>
          <div className="mb-3">
            <label htmlFor="reg-name" className="form-label small fw-semibold">Full Name</label>
            <input id="reg-name" type="text" autoComplete="name" className="form-control" placeholder="Enter your full name" required minLength={3} maxLength={100}
              value={form.name} onChange={e => setForm({ ...form, name: e.target.value })} />
            <div className="invalid-feedback">Name must be at least 3 characters.</div>
          </div>
          <div className="mb-3">
            <label htmlFor="reg-email" className="form-label small fw-semibold">Email Address</label>
            <input id="reg-email" type="email" autoComplete="email" className="form-control" placeholder="you@example.com" required
              value={form.email} onChange={e => setForm({ ...form, email: e.target.value })} />
            <div className="invalid-feedback">Enter a valid email address.</div>
          </div>
          <div className="mb-3">
            <label htmlFor="reg-phone" className="form-label small fw-semibold">Phone Number <span className="text-muted fw-normal">(optional)</span></label>
            <input id="reg-phone" type="tel" autoComplete="tel" className="form-control" placeholder="e.g. 9876543210"
              pattern="[0-9+()\-\s]{6,32}"
              value={form.phone} onChange={e => setForm({ ...form, phone: e.target.value })} />
            <div className="invalid-feedback">Enter a valid phone number (6–32 digits, spaces, + ( ) - allowed).</div>
          </div>
          <div className="mb-2">
            <label htmlFor="reg-password" className="form-label small fw-semibold">Password</label>
            <div className="position-relative">
              <input id="reg-password" type={showPw ? 'text' : 'password'} autoComplete="new-password" className="form-control" placeholder="Create a password"
                required minLength={8} maxLength={72} aria-describedby="reg-pw-hint"
                value={form.password} onChange={e => { setForm({ ...form, password: e.target.value }); calcStrength(e.target.value); }} />
              <button type="button" className="btn btn-link position-absolute p-0 border-0"
                style={{ right: 14, top: 9, color: 'var(--slate-light)' }}
                aria-label={showPw ? 'Hide password' : 'Show password'} aria-pressed={showPw}
                onClick={() => setShowPw(!showPw)}>
                <i className={`bi ${showPw ? 'bi-eye-slash' : 'bi-eye'}`} aria-hidden="true"></i>
              </button>
              <div className="invalid-feedback">Password must be 8–72 characters.</div>
            </div>
            <div className="pw-strength"><div className="pw-strength-bar" style={{ width: pwStrength.width, background: pwStrength.color }}></div></div>
            <small id="reg-pw-hint" className="text-muted">{pwStrength.label}</small>
          </div>
          <div className="mb-3">
            <label htmlFor="reg-confirm" className="form-label small fw-semibold">Confirm Password</label>
            <input id="reg-confirm" type="password" autoComplete="new-password" className="form-control" placeholder="Re-enter password" required
              value={form.confirm} onChange={e => setForm({ ...form, confirm: e.target.value })} />
          </div>
          <div className="form-check mb-3">
            <input className="form-check-input" type="checkbox" id="terms" required />
            <label className="form-check-label small" htmlFor="terms">I understand this is a course demo and not a real store</label>
          </div>
          <button type="submit" className="btn btn-primary w-100 btn-lg" disabled={loading}>
            {loading ? <><span className="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Creating account...</> : 'Create Account'}
          </button>
        </form>
        <p className="text-center small text-muted mt-4 mb-0">
          Already have an account? <Link to="/login" className="text-violet fw-semibold">Log in</Link>
        </p>
      </div>
    </div>
  );
}
