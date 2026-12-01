import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { useAuth } from './AuthContext';
import { cart as cartApi } from '../services/api';
import { WishlistStore } from '../utils/wishlist';

const CommerceContext = createContext(null);

export function CommerceProvider({ children }) {
  const { user } = useAuth();
  const [cartCount, setCartCount]       = useState(0);
  const [wishlist, setWishlist]         = useState(() => WishlistStore.get());

  const refreshCart = useCallback(async () => {
    if (!user) { setCartCount(0); return 0; }
    try {
      const r = await cartApi.get();
      const n = (r.data || []).reduce((s, i) => s + i.quantity, 0);
      setCartCount(n);
      return n;
    } catch {
      return null;
    }
  }, [user]);

  useEffect(() => { refreshCart(); }, [refreshCart]);

  // Keep wishlist in sync with other tabs.
  useEffect(() => {
    const sync = () => setWishlist(WishlistStore.get());
    window.addEventListener('storage', sync);
    window.addEventListener('focus', sync);
    return () => {
      window.removeEventListener('storage', sync);
      window.removeEventListener('focus', sync);
    };
  }, []);

  const addToWishlist = useCallback((p) => { WishlistStore.add(p); setWishlist(WishlistStore.get()); }, []);
  const removeFromWishlist = useCallback((id) => { WishlistStore.remove(id); setWishlist(WishlistStore.get()); }, []);
  const clearWishlist = useCallback(() => { WishlistStore.clear(); setWishlist([]); }, []);
  const isWishlisted = useCallback((id) => wishlist.some(i => i.id === id), [wishlist]);
  const toggleWishlist = useCallback((p) => {
    if (WishlistStore.has(p.id)) { WishlistStore.remove(p.id); setWishlist(WishlistStore.get()); return false; }
    WishlistStore.add(p); setWishlist(WishlistStore.get()); return true;
  }, []);

  const value = useMemo(() => ({
    cartCount, setCartCount, refreshCart,
    wishlist, wishlistCount: wishlist.length,
    addToWishlist, removeFromWishlist, clearWishlist, isWishlisted, toggleWishlist,
  }), [cartCount, refreshCart, wishlist, addToWishlist, removeFromWishlist, clearWishlist, isWishlisted, toggleWishlist]);

  return <CommerceContext.Provider value={value}>{children}</CommerceContext.Provider>;
}

export const useCommerce = () => useContext(CommerceContext);
