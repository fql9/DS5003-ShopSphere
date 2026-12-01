import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { orders as ordersApi, getApiError } from '../services/api';
import { useAuth } from '../context/AuthContext';
import { useCommerce } from '../context/CommerceContext';
import AsyncState from '../components/AsyncState';
import PricingBreakdown from '../components/PricingBreakdown';
import { formatDate, money, paymentStatusLabel } from '../utils/helpers';

const PLACEHOLDER = 'https://images.unsplash.com/photo-1523275335684-37898b6baf30?w=100&q=80';

export default function OrderConfirmation() {
  const { orderId } = useParams();
  const { user } = useAuth();
  const { refreshCart } = useCommerce();
  const [details, setDetails] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError]     = useState('');

  const load = useCallback(async () => {
    setLoading(true); setError('');
    try {
      const r = await ordersApi.getById(orderId); // read-only: the order was already placed
      setDetails(r.data);
    } catch (err) {
      setError(getApiError(err, 'Could not load this order.').message);
    } finally { setLoading(false); }
  }, [orderId]);

  useEffect(() => { load(); refreshCart(); }, [load]); // eslint-disable-line react-hooks/exhaustive-deps

  const order = details?.order;
  const items = details?.items || [];

  return (
    <div className="container py-5" style={{ maxWidth: 760 }}>
      <AsyncState loading={loading} error={error} onRetry={load} loadingText="Loading your order...">
        {order && (
          <>
            <div className="text-center mb-5">
              <div className="success-check"><i className="bi bi-check-lg" aria-hidden="true"></i></div>
              <h2 className="mb-2">Order Placed</h2>
              <p className="text-muted mb-0">
                Thank you for shopping with ShopSphere (DS5003 course demo). You can follow this order any time under{' '}
                <Link to="/orders">My Orders</Link>.
              </p>
            </div>

            <div className="invoice-box">
              <div className="d-flex justify-content-between flex-wrap mb-4 pb-3 border-bottom">
                <div>
                  <h5 className="mb-1">Order #{order.id}</h5>
                  <small className="text-muted">Placed on {formatDate(order.orderDate)}</small>
                </div>
                <span className="badge text-bg-success align-self-start rounded-pill px-3 py-2">{order.status}</span>
              </div>
              <div className="row mb-4 g-3">
                <div className="col-md-4">
                  <h6 className="text-violet small text-uppercase">Customer</h6>
                  <p className="mb-0 small">{user?.name}</p>
                </div>
                <div className="col-md-4">
                  <h6 className="text-violet small text-uppercase">Shipping Address</h6>
                  <p className="mb-0 small">{order.shippingAddress || 'Not provided'}</p>
                </div>
                <div className="col-md-4">
                  <h6 className="text-violet small text-uppercase">Payment</h6>
                  <p className="mb-0 small">{order.paymentMethod}</p>
                  <p className="mb-0 small text-muted">{paymentStatusLabel(order.paymentStatus, order.paymentMethod)}</p>
                </div>
              </div>
              <h6 className="text-violet small text-uppercase mb-3">Order Items</h6>
              <table className="table">
                <thead><tr className="small text-muted"><th>Product</th><th>Qty</th><th className="text-end">Price</th></tr></thead>
                <tbody>
                  {items.map(i => (
                    <tr key={i.id}>
                      <td>
                        <div className="d-flex align-items-center gap-2">
                          <img src={i.imageUrl || PLACEHOLDER} style={{ width: 44, height: 44, borderRadius: 8, objectFit: 'cover' }} alt="" />
                          <span className="small">{i.productName || `Product #${i.productId}`}</span>
                        </div>
                      </td>
                      <td>{i.quantity}</td>
                      <td className="text-end">{money(i.lineTotal, { decimals: true })}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
              <div className="d-flex justify-content-end">
                <div style={{ minWidth: 260 }}>
                  <PricingBreakdown order={order} totalLabel={order.paymentMethod === 'COD' ? 'Total Due' : 'Order Total'} />
                </div>
              </div>
            </div>

            <div className="d-flex gap-3 justify-content-center mt-4 flex-wrap">
              <button type="button" className="btn btn-light-soft btn-lg" onClick={() => window.print()}>
                <i className="bi bi-printer me-1" aria-hidden="true"></i> Print Summary
              </button>
              <Link to={`/order-details/${order.id}`} className="btn btn-light-soft btn-lg">View Order Details</Link>
              <Link to="/products" className="btn btn-coral btn-lg">
                <i className="bi bi-bag me-1" aria-hidden="true"></i> Continue Shopping
              </Link>
            </div>
          </>
        )}
      </AsyncState>
    </div>
  );
}
