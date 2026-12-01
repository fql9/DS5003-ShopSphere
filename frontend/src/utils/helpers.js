export function showToast(msg, isError = false) {
  const toast = document.getElementById('toastShop');
  const msgEl = document.getElementById('toastMessage');
  if (!toast || !msgEl) return;
  toast.setAttribute('role', isError ? 'alert' : 'status');
  toast.setAttribute('aria-live', isError ? 'assertive' : 'polite');
  msgEl.textContent = msg;
  const ico = toast.querySelector('.ico');
  if (ico) ico.style.background = isError ? 'var(--coral-dark)' : 'var(--success)';
  toast.classList.add('show');
  clearTimeout(toast._t);
  toast._t = setTimeout(() => toast.classList.remove('show'), 2600);
}

export function hideLoader() {
  const loader = document.getElementById('globalLoader');
  if (loader) setTimeout(() => loader.classList.add('hide'), 350);
}

export function initReveal() {
  setTimeout(() => {
    const els = document.querySelectorAll('.reveal:not(.in)');
    const obs = new IntersectionObserver((entries) => {
      entries.forEach(e => { if (e.isIntersecting) { e.target.classList.add('in'); obs.unobserve(e.target); } });
    }, { threshold: 0.12 });
    els.forEach((el, i) => { el.style.transitionDelay = (i % 4) * 0.08 + 's'; obs.observe(el); });
  }, 100);
}

export function normalizeProduct(p) {
  return {
    id: p.id, name: p.name, description: p.description || '',
    category: p.category, price: Number(p.price),
    mrp: p.mrp ? Number(p.mrp) : null, qty: p.quantity,
    img: p.imageUrl || 'https://images.unsplash.com/photo-1523275335684-37898b6baf30?w=400&q=80'
  };
}

export function deriveCategories(products) {
  const counts = {};
  products.forEach(p => { counts[p.category] = (counts[p.category] || 0) + 1; });
  const icons = { Electronics: 'bi-cpu', Fashion: 'bi-bag-heart', Home: 'bi-house-heart' };
  return Object.keys(counts).map(name => ({ name, count: counts[name], icon: icons[name] || 'bi-grid' }));
}

export function statusBadgeClass(status) {
  return ({ DELIVERED:'badge-delivered', SHIPPED:'badge-shipped', CONFIRMED:'badge-shipped', PENDING:'badge-processing', CANCELLED:'badge-pending' })[status] || 'badge-processing';
}

// ---- Pricing / formatting (the server is the source of truth for totals) ----
export const FREE_SHIPPING_THRESHOLD = 2000;
export const FLAT_SHIPPING = 99;

export function money(n, { decimals = false } = {}) {
  const v = Number(n || 0);
  return '₹' + v.toLocaleString('en-IN', decimals
    ? { minimumFractionDigits: 2, maximumFractionDigits: 2 }
    : { maximumFractionDigits: 2 });
}

export function formatDate(d, opts = { year: 'numeric', month: 'long', day: 'numeric' }) {
  return d ? new Date(d).toLocaleDateString('en-IN', opts) : 'N/A';
}

export function paymentStatusLabel(status, method) {
  switch (status) {
    case 'SIMULATED':   return 'Simulated (demo — no real charge)';
    case 'PAYMENT_DUE': return 'Payment due on delivery';
    case 'PAID':        return method === 'COD' ? 'Paid (collected on delivery)' : 'Paid';
    default:            return status || 'N/A';
  }
}

// ---- Checkout draft (kept in sessionStorage; never contains card data) ----
const DRAFT_KEY = 'shopsphere_checkout_draft';

export function newCheckoutKey() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') return crypto.randomUUID();
  const bytes = new Uint8Array(16);
  if (typeof crypto !== 'undefined' && crypto.getRandomValues) crypto.getRandomValues(bytes);
  else for (let i = 0; i < 16; i++) bytes[i] = Math.floor(Math.random() * 256);
  return Array.from(bytes, b => b.toString(16).padStart(2, '0')).join('');
}

export const CheckoutDraft = {
  get() {
    try { return JSON.parse(sessionStorage.getItem(DRAFT_KEY)) || null; }
    catch { return null; }
  },
  save(draft) { sessionStorage.setItem(DRAFT_KEY, JSON.stringify(draft)); },
  /** Returns the existing draft or creates one with a fresh idempotency key. */
  ensure() {
    const existing = CheckoutDraft.get();
    if (existing?.checkoutKey) return existing;
    const draft = { checkoutKey: newCheckoutKey(), form: null, paymentMethod: 'CARD', shippingAddress: '' };
    CheckoutDraft.save(draft);
    return draft;
  },
  clear() { sessionStorage.removeItem(DRAFT_KEY); },
};

// Where to go after login: the saved return URL (same-origin paths only), else a role default.
export function postLoginTarget(user, from) {
  const safe = typeof from === 'string' && from.startsWith('/') && !from.startsWith('//') ? from : null;
  if (user.role === 'ADMIN') return safe && safe.startsWith('/admin') ? safe : '/admin/dashboard';
  return safe && !safe.startsWith('/admin') && !['/login', '/register'].includes(safe) ? safe : '/';
}

