import { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { auth, getApiError, invalidateCsrf, setUnauthorizedHandler } from '../services/api';

const AuthContext = createContext(null);

function normalize(data) {
  if (!data) return null;
  return {
    id:     data.id     || data.userId || null,
    name:   data.name   || '',
    email:  data.email  || '',
    phone:  data.phone  || '',
    role:   data.role   || 'CUSTOMER',
    status: data.status || 'ACTIVE',
  };
}

/** Error thrown by login(): carries the backend `code` (e.g. ACCOUNT_BLOCKED, INVALID_CREDENTIALS). */
function toAuthError(err) {
  const info = getApiError(err, 'Login failed. Please try again.');
  return Object.assign(new Error(info.message), { code: info.code, status: info.status });
}

export function AuthProvider({ children }) {
  const [user, setUser]       = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    auth.me()
      .then(r => setUser(normalize(r.data)))
      .catch(() => setUser(null))   // 401 = not logged in
      .finally(() => setLoading(false));
  }, []);

  // A 401 from any protected API call means the session is gone: clear the user and let
  // <Protected> redirect to /login (it stores the current URL as the return target).
  // We deliberately do NOT hard-redirect, so the return URL and in-memory state survive.
  useEffect(() => {
    setUnauthorizedHandler(() => setUser(null));
    return () => setUnauthorizedHandler(null);
  }, []);

  const login = useCallback(async (email, password) => {
    try {
      const r = await auth.login({ email, password });
      invalidateCsrf(); // the server rotates the CSRF token on login
      const u = normalize(r.data);
      setUser(u);
      return u;
    } catch (err) {
      throw toAuthError(err);
    }
  }, []);

  const logout = useCallback(async () => {
    await auth.logout().catch(() => {});
    invalidateCsrf();
    setUser(null);
  }, []);

  return (
    <AuthContext.Provider value={{ user, login, logout, loading }}>
      {!loading && children}
    </AuthContext.Provider>
  );
}

export const useAuth = () => useContext(AuthContext);
