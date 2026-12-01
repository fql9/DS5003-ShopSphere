import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { cart, getApiError } from '../services/api';
import { useCommerce } from '../context/CommerceContext';
import AsyncState from '../components/AsyncState';
import { FLAT_SHIPPING, FREE_SHIPPING_THRESHOLD, money, showToast } from '../utils/helpers';

const PLACEHOLDER = 'https://images.unsplash.com/photo-1523275335684-37898b6baf30?w=200&q=80';

export default function Cart() {
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError]     = useState('');
  const [busyId, setBusyId]   = useState(null);
  const { setCartCount } = useCommerce();

  const load = useCallback(async () => {
    setError('');
    try {
      const r = await cart.summary();
      setSummary(r.data);
      setCartCount((r.data.items || []).reduce((s, i) => s + i.quantity, 0));
    } catch (err) {
      setError(getApiError(err, 'Failed to load your cart.').message);
    } finally {
      setLoading(false);
    }
  }, [setCartCount]);

  useEffect(() => { load(); }, [load]);

  const retry = () => { setLoading(true); load(); };

  const removeItem = async (cartId) => {
    setBusyId(cartId);
    try { await cart.remove(cartId); showToast('Item removed from cart'); await load(); }
    catch (err) { showToast(getApiError(err, 'Failed to remove item').message, true); }
    finally { setBusyId(null); }
  };

  const update = async (item, qty) => {
    if (qty < 1) return removeItem(item.cartId);
    setBusyId(item.cartId);
    try { await cart.update(item.cartId, qty); await load(); }
    catch (err) { showToast(getApiError(err, 'Failed to update quantity').message, true); await load(); }
    finally { setBusyId(null); }
  };

  const items = summary?.items || [];

  const emptyContent = (
    <div className="container py-4">
      <div className="text-center py-5">
        <i className="bi bi-cart-x" style={{ fontSize: '3.5rem', color: 'var(--border)' }} aria-hidden="true"></i>
        <h4 className="mt-3">Your cart is empty</h4>
        <p className="text-muted">Looks like you haven't added anything yet.</p>
        <Link to="/products" className="btn btn-primary btn-lg mt-2">Continue Shopping</Link>
      </div>
    </div>
  );

  return (
    <div className="container py-4">
      <nav className="breadcrumb-shop"><Link to="/">Home</Link> / <span className="text-dark fw-semibold">Shopping Cart</span></nav>
      <h2 className="section-title mb-4">Your Shopping Cart</h2>

      <AsyncState loading={loading} error={error} onRetry={retry} loadingText="Loading your cart..."
        empty={items.length === 0} emptyContent={emptyContent}>
        {summary && (
          <div className="row g-4">
            <div className="col-lg-8">
              <div className="table-responsive">
                <table className="table cart-table align-middle">
                  <thead>
                    <tr className="text-muted small text-uppercase">
                      <th>Product</th><th>Price</th><th>Quantity</th><th>Total</th><th><span className="visually-hidden">Remove</span></th>
                    </tr>
                  </thead>
                  <tbody>
                    {items.map(i => {
                      const atMax = i.stock != null && i.quantity >= i.stock;
                      const lineTotal = i.lineTotal ?? Number(i.price) * i.quantity;
                      return (
                        <tr key={i.cartId} className="cart-row">
                          <td>
                            <div className="d-flex align-items-center gap-3">
                              <img src={i.imageUrl || PLACEHOLDER} alt={i.productName} />
                              <div>
                                <div className="fw-semibold">{i.productName}</div>
                                {i.stock != null && i.quantity > i.stock && (
                                  <div className="small text-danger">Only {i.stock} in stock</div>
                                )}
                              </div>
                            </div>
                          </td>
                          <td>{money(i.price)}</td>
                          <td>
                            <div className="qty-selector">
                              <button type="button" aria-label={`Decrease quantity of ${i.productName}`}
                                disabled={busyId === i.cartId} onClick={() => update(i, i.quantity - 1)}>−</button>
                              <input type="text" value={i.quantity} readOnly aria-label={`Quantity of ${i.productName}`} />
                              <button type="button" aria-label={`Increase quantity of ${i.productName}`}
                                disabled={busyId === i.cartId || atMax} onClick={() => update(i, i.quantity + 1)}>+</button>
                            </div>
                          </td>
                          <td className="fw-bold">{money(lineTotal)}</td>
                          <td>
                            <button type="button" className="btn btn-sm text-danger" aria-label={`Remove ${i.productName}`}
                              disabled={busyId === i.cartId} onClick={() => removeItem(i.cartId)}>
                              <i className="bi bi-trash3" aria-hidden="true"></i>
                            </button>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
              <Link to="/products" className="btn btn-light-soft"><i className="bi bi-arrow-left me-1"></i> Continue Shopping</Link>
            </div>

            <div className="col-lg-4">
              <div className="summary-card">
                <h5 className="mb-3">Order Summary</h5>
                <div className="summary-row"><span>Subtotal</span><span>{money(summary.subtotal, { decimals: true })}</span></div>
                <div className="summary-row"><span>Shipping</span><span>{Number(summary.shipping) === 0 ? 'FREE' : money(summary.shipping, { decimals: true })}</span></div>
                <div className="summary-row"><span>Tax</span><span>{money(summary.tax, { decimals: true })}</span></div>
                <div className="summary-row total"><span>Total</span><span>{money(summary.total, { decimals: true })}</span></div>
                <p className="small text-muted mt-2 mb-0">
                  Free shipping on orders of {money(FREE_SHIPPING_THRESHOLD)} or more; otherwise flat {money(FLAT_SHIPPING)}.
                  Totals are calculated by the server.
                </p>
                <Link to="/checkout" className="btn btn-coral btn-lg w-100 mt-3">
                  Proceed to Checkout <i className="bi bi-arrow-right ms-1"></i>
                </Link>
              </div>
            </div>
          </div>
        )}
      </AsyncState>
    </div>
  );
}
