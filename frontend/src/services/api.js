import axios from 'axios';

const API_BASE_URL = (import.meta.env.VITE_API_URL || '/api').replace(/\/$/, '');
const CSRF_COOKIE = 'XSRF-TOKEN';
const CSRF_HEADER = 'X-XSRF-TOKEN';
const SAFE_METHODS = ['get', 'head', 'options'];

const api = axios.create({
  baseURL: API_BASE_URL,
  withCredentials: true,
  headers: { 'Content-Type': 'application/json' }
});

// Plain client used only to bootstrap the CSRF token (avoids interceptor recursion).
const csrfClient = axios.create({ baseURL: API_BASE_URL, withCredentials: true });

// ---------------------------------------------------------------- CSRF -----
let csrfToken = null;      // fallback when the cookie is not readable (cross-origin API)
let csrfHeaderName = CSRF_HEADER;
let csrfInFlight = null;

function readCookie(name) {
  if (typeof document === 'undefined') return null;
  const match = document.cookie.split('; ').find(c => c.startsWith(name + '='));
  return match ? decodeURIComponent(match.slice(name.length + 1)) : null;
}

export function invalidateCsrf() {
  csrfToken = null;
}

/** Make sure we have a CSRF token (cookie or in-memory). Pass force=true to refetch. */
export async function ensureCsrf(force = false) {
  if (!force) {
    const fromCookie = readCookie(CSRF_COOKIE);
    if (fromCookie) return fromCookie;
    if (csrfToken) return csrfToken;
  }
  if (!csrfInFlight) {
    csrfInFlight = csrfClient.get('/csrf')
      .then(res => {
        csrfToken = res.data?.token || null;
        if (res.data?.headerName) csrfHeaderName = res.data.headerName;
        return readCookie(CSRF_COOKIE) || csrfToken;
      })
      .finally(() => { csrfInFlight = null; });
  }
  return csrfInFlight;
}

api.interceptors.request.use(async (config) => {
  const method = (config.method || 'get').toLowerCase();
  if (SAFE_METHODS.includes(method)) return config;
  try {
    const token = await ensureCsrf();
    if (token) config.headers.set(csrfHeaderName, token);
  } catch {
    // Let the request go out; the server will answer with a clear error.
  }
  return config;
});

// ------------------------------------------------------ 401 / CSRF retry ----
let unauthorizedHandler = null;
export function setUnauthorizedHandler(fn) {
  unauthorizedHandler = fn;
}

const AUTH_PATHS = ['/users/login', '/users/register', '/users/logout', '/users/me', '/csrf'];
const isAuthRequest = (url = '') => AUTH_PATHS.some(p => url.includes(p));

api.interceptors.response.use(
  res => res,
  async (err) => {
    const status = err.response?.status;
    const config = err.config;
    const method = (config?.method || 'get').toLowerCase();

    // A stale CSRF token yields 403 without our ProblemDetail code: refresh once and retry.
    if (
      status === 403 &&
      config &&
      !config._csrfRetried &&
      !SAFE_METHODS.includes(method) &&
      !isAuthRequest(config.url) &&
      !err.response?.data?.code
    ) {
      config._csrfRetried = true;
      try {
        const token = await ensureCsrf(true);
        if (token) config.headers.set(csrfHeaderName, token);
        return api.request(config);
      } catch {
        return Promise.reject(err);
      }
    }

    if (status === 401 && !isAuthRequest(config?.url)) {
      unauthorizedHandler?.(err);
    }
    return Promise.reject(err);
  }
);

// ------------------------------------------------------------- errors ------
/**
 * Normalise an axios/Spring ProblemDetail error.
 * Returns { message, code, status, fieldErrors, data }.
 */
export function getApiError(err, fallback = 'Something went wrong. Please try again.') {
  const status = err?.response?.status ?? null;
  const data = err?.response?.data;
  if (data && typeof data === 'object') {
    const code = data.code || data.properties?.code || null;
    const fieldErrors = data.fieldErrors || data.properties?.fieldErrors || null;
    let message = data.detail || data.message || data.title || fallback;
    if (fieldErrors && typeof fieldErrors === 'object') {
      const parts = Object.entries(fieldErrors).map(([field, msgs]) =>
        `${field}: ${Array.isArray(msgs) ? msgs.join(', ') : msgs}`);
      if (parts.length) message = `${message} (${parts.join('; ')})`;
    }
    return { message, code, status, fieldErrors, data };
  }
  if (typeof data === 'string' && data.trim()) {
    return { message: data, code: null, status, fieldErrors: null, data };
  }
  if (!err?.response) {
    return { message: 'Cannot reach the server. Check your connection and try again.', code: 'NETWORK_ERROR', status: null, fieldErrors: null, data: null };
  }
  return { message: err?.message || fallback, code: null, status, fieldErrors: null, data: null };
}

// ---------------------------------------------------------------- APIs -----
export const auth = {
  register: (data) => api.post('/users/register', data),
  login:    (data) => api.post('/users/login', data),
  logout:   ()     => api.post('/users/logout'),
  me:       ()     => api.get('/users/me'),
};

export const products = {
  getAll:  (params)     => api.get('/products', { params }),
  getById: (id)         => api.get(`/products/${id}`),
  create:  (data)       => api.post('/products', data),
  update:  (id, data)   => api.put(`/products/${id}`, data),
  remove:  (id)         => api.delete(`/products/${id}`),
};

export const cart = {
  get:     ()                        => api.get('/cart'),
  summary: ()                        => api.get('/cart/summary'),
  add:     (productId, quantity = 1) => api.post('/cart', { productId, quantity }),
  update:  (id, quantity)            => api.put(`/cart/${id}`, { quantity }),
  remove:  (id)                      => api.delete(`/cart/${id}`),
};

export const orders = {
  /** data: { shippingAddress, paymentMethod: 'CARD'|'UPI'|'COD', checkoutKey } */
  place: ({ shippingAddress, paymentMethod, checkoutKey }) =>
    api.post('/orders', { shippingAddress, paymentMethod, checkoutKey }),
  myOrders: ()   => api.get('/orders'),
  getById:  (id) => api.get(`/orders/${id}`),
};

export const admin = {
  users:             ()           => api.get('/admin/users'),
  updateUserStatus:  (id, status) => api.patch(`/admin/users/${id}/status`, { status }),
  orders:            ()           => api.get('/admin/orders'),
  orderDetails:      (id)         => api.get(`/admin/orders/${id}`),
  updateOrderStatus: (id, status) => api.patch(`/admin/orders/${id}/status`, { status }),
  dashboard:         (range = '7d') => api.get('/admin/dashboard', { params: { range } }),
};

export const inventory = {
  getProducts:       ()          => api.get('/admin/inventory/products'),
  getAll:            ()          => api.get('/admin/inventory'),
  getProductHistory: (productId) => api.get(`/admin/inventory/product/${productId}`),
  stockIn:     ({ productId, quantity, reason }) => api.post('/admin/inventory/stock-in',  { productId, quantity, reason }),
  stockOut:    ({ productId, quantity, reason }) => api.post('/admin/inventory/stock-out', { productId, quantity, reason }),
  returnStock: ({ productId, quantity, reason }) => api.post('/admin/inventory/return',    { productId, quantity, reason }),
  /** Sets an absolute stock level (quantity is the new level). */
  adjust:      ({ productId, quantity, reason }) => api.post('/admin/inventory/adjust',    { productId, quantity, reason }),
};

export default api;
