import { useCallback, useEffect, useState } from 'react';
import { admin, getApiError } from '../../services/api';
import AsyncState from '../../components/AsyncState';
import PricingBreakdown from '../../components/PricingBreakdown';
import { formatDate, money, paymentStatusLabel, showToast, statusBadgeClass } from '../../utils/helpers';
import AdminLayout from './AdminLayout';

const STATUSES = ['PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED'];
// Mirrors the backend state machine; the server remains the authority (409 on invalid transitions).
const ALLOWED = {
  PENDING:   ['CONFIRMED', 'CANCELLED'],
  CONFIRMED: ['SHIPPED', 'CANCELLED'],
  SHIPPED:   ['DELIVERED'],
  DELIVERED: [],
  CANCELLED: [],
};
const PLACEHOLDER = 'https://images.unsplash.com/photo-1523275335684-37898b6baf30?w=100&q=80';

export default function OrderManagement() {
  const [orders, setOrders]   = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError]     = useState('');
  const [search, setSearch]   = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [updatingId, setUpdatingId] = useState(null);

  const [detail, setDetail]   = useState(null);   // { order, items }
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError]     = useState('');
  const [detailId, setDetailId]           = useState(null);

  const load = useCallback(async () => {
    setError('');
    try {
      const r = await admin.orders();
      setOrders(r.data || []);
    } catch (err) {
      setError(getApiError(err, 'Failed to load orders').message);
    } finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  const reload = () => { setLoading(true); load(); };

  const loadDetail = useCallback(async (id) => {
    setDetailId(id); setDetailLoading(true); setDetailError(''); setDetail(null);
    try {
      const r = await admin.orderDetails(id);
      setDetail(r.data);
    } catch (err) {
      setDetailError(getApiError(err, 'Failed to load order details').message);
    } finally { setDetailLoading(false); }
  }, []);

  const updateStatus = async (id, status) => {
    setUpdatingId(id);
    try {
      const r = await admin.updateOrderStatus(id, status);
      const next = r.data?.status || status;
      setOrders(prev => prev.map(o => o.id === id ? { ...o, status: next } : o));
      if (detailId === id) loadDetail(id);
      showToast(`Order #${id} marked as ${next}`);
    } catch (err) {
      const info = getApiError(err, 'Failed to update order');
      if (info.status === 409) {
        // Invalid transition or the order was changed elsewhere: show why and refresh from the server.
        const allowed = info.data?.allowed ? ` Allowed next: ${[].concat(info.data.allowed).join(', ') || 'none'}.` : '';
        showToast(`${info.message}${allowed}`, true);
        load();
        if (detailId === id) loadDetail(id);
      } else {
        showToast(info.message, true);
      }
    } finally { setUpdatingId(null); }
  };

  const nameOf = (o) => o.customerName || `User #${o.userId}`;
  const q = search.trim().toLowerCase();
  const list = orders.filter(o =>
    (!q || String(o.id).includes(q) || nameOf(o).toLowerCase().includes(q) || (o.customerEmail || '').toLowerCase().includes(q)) &&
    (!statusFilter || o.status === statusFilter)
  );

  const order = detail?.order;

  return (
    <AdminLayout title="Order Management" subtitle="Track and update customer orders.">
      <div className="admin-card reveal in">
        <div className="d-flex justify-content-between align-items-center mb-3 flex-wrap gap-2">
          <h6 className="fw-bold mb-0">All Orders ({orders.length})</h6>
          <div className="d-flex gap-2 flex-wrap">
            <label htmlFor="om-status" className="visually-hidden">Filter by status</label>
            <select id="om-status" className="form-select form-select-sm w-auto" value={statusFilter} onChange={e => setStatusFilter(e.target.value)}>
              <option value="">All Status</option>
              {STATUSES.map(s => <option key={s} value={s}>{s}</option>)}
            </select>
            <label htmlFor="om-search" className="visually-hidden">Search orders</label>
            <input id="om-search" type="text" className="form-control form-control-sm w-auto" placeholder="Search order/customer..." value={search} onChange={e => setSearch(e.target.value)} />
          </div>
        </div>

        <AsyncState loading={loading} error={error} onRetry={reload} loadingText="Loading orders...">
          <div className="table-responsive">
            <table className="table table-admin mb-0">
              <thead><tr><th>Order ID</th><th>Customer</th><th>Amount</th><th>Payment</th><th>Status</th><th>Date</th><th>Details</th></tr></thead>
              <tbody>
                {list.length === 0 && <tr><td colSpan={7} className="text-center text-muted py-3">No orders found.</td></tr>}
                {list.map(o => {
                  const options = [o.status, ...(ALLOWED[o.status] || [])];
                  return (
                    <tr key={o.id}>
                      <td className="fw-semibold">#{o.id}</td>
                      <td>
                        <div className="small fw-semibold">{nameOf(o)}</div>
                        {o.customerEmail && <div className="small text-muted">{o.customerEmail}</div>}
                      </td>
                      <td>{money(o.totalAmount, { decimals: true })}</td>
                      <td className="small">
                        {o.paymentMethod || '—'}
                        {o.paymentStatus && <div className="text-muted" style={{ fontSize: '.72rem' }}>{o.paymentStatus.replace('_', ' ')}</div>}
                      </td>
                      <td>
                        <label htmlFor={`status-${o.id}`} className="visually-hidden">Status of order {o.id}</label>
                        <select id={`status-${o.id}`} className="form-select form-select-sm" style={{ fontSize: '.78rem' }}
                          value={o.status} disabled={updatingId === o.id || options.length === 1}
                          onChange={e => updateStatus(o.id, e.target.value)}>
                          {options.map(s => <option key={s} value={s}>{s}</option>)}
                        </select>
                      </td>
                      <td className="small">{o.orderDate ? new Date(o.orderDate).toLocaleDateString('en-IN') : '—'}</td>
                      <td>
                        <button type="button" className="btn btn-sm btn-light-soft" data-bs-toggle="modal" data-bs-target="#orderModal"
                          aria-label={`View order ${o.id}`} onClick={() => loadDetail(o.id)}>
                          <i className="bi bi-eye" aria-hidden="true"></i>
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </AsyncState>
      </div>

      <div className="modal fade" id="orderModal" tabIndex="-1" aria-labelledby="orderModalTitle" aria-hidden="true">
        <div className="modal-dialog modal-dialog-centered modal-lg">
          <div className="modal-content" style={{ borderRadius: 18 }}>
            <div className="modal-header border-0">
              <h5 className="modal-title" id="orderModalTitle">Order Details</h5>
              <button type="button" className="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div className="modal-body">
              <AsyncState loading={detailLoading} error={detailError} onRetry={() => loadDetail(detailId)} loadingText="Loading order...">
                {order && (
                  <div>
                    <div className="d-flex justify-content-between mb-3">
                      <h6 className="mb-0">Order #{order.id}</h6>
                      <span className={`badge-status ${statusBadgeClass(order.status)}`}>{order.status}</span>
                    </div>
                    <div className="row small g-2 mb-3">
                      <div className="col-4 col-md-3"><strong>Customer:</strong></div>
                      <div className="col-8 col-md-9">{order.customerName || `User #${order.userId}`}{order.customerEmail ? ` (${order.customerEmail})` : ''}</div>
                      <div className="col-4 col-md-3"><strong>Payment:</strong></div>
                      <div className="col-8 col-md-9">{order.paymentMethod || '—'} — {paymentStatusLabel(order.paymentStatus, order.paymentMethod)}</div>
                      <div className="col-4 col-md-3"><strong>Shipping:</strong></div>
                      <div className="col-8 col-md-9">{order.shippingAddress || '—'}</div>
                      <div className="col-4 col-md-3"><strong>Date:</strong></div>
                      <div className="col-8 col-md-9">{formatDate(order.orderDate)}</div>
                    </div>

                    <div className="table-responsive">
                      <table className="table table-admin align-middle mb-3">
                        <thead><tr><th>Product</th><th className="text-center">Qty</th><th className="text-end">Price</th><th className="text-end">Total</th></tr></thead>
                        <tbody>
                          {(detail.items || []).map(i => (
                            <tr key={i.id}>
                              <td>
                                <div className="d-flex align-items-center gap-2">
                                  <img src={i.imageUrl || PLACEHOLDER} alt="" style={{ width: 40, height: 40, objectFit: 'cover', borderRadius: 8 }} />
                                  <span className="small fw-semibold">{i.productName || `Product #${i.productId}`}</span>
                                </div>
                              </td>
                              <td className="text-center">{i.quantity}</td>
                              <td className="text-end">{money(i.price, { decimals: true })}</td>
                              <td className="text-end fw-semibold">{money(i.lineTotal, { decimals: true })}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                    <div className="d-flex justify-content-end">
                      <div style={{ minWidth: 260 }}><PricingBreakdown order={order} /></div>
                    </div>
                  </div>
                )}
              </AsyncState>
            </div>
          </div>
        </div>
      </div>
    </AdminLayout>
  );
}
