import { useCallback, useEffect, useMemo, useState } from 'react';
import AdminLayout from './AdminLayout';
import AsyncState from '../../components/AsyncState';
import { inventory, getApiError } from '../../services/api';
import { money, showToast } from '../../utils/helpers';

const OPERATIONS = {
  'stock-in': { label: 'Stock In',     call: inventory.stockIn,     qtyLabel: 'Quantity to add',       help: 'Adds units to stock (e.g. a supplier delivery).' },
  'stock-out': { label: 'Stock Out',   call: inventory.stockOut,    qtyLabel: 'Quantity to remove',    help: 'Removes units (damage, loss, manual sale). Cannot go below zero.' },
  'return':  { label: 'Return',        call: inventory.returnStock, qtyLabel: 'Quantity returned',     help: 'Puts returned units back into stock.' },
  'adjust':  { label: 'Adjust (set)',  call: inventory.adjust,      qtyLabel: 'New stock level',       help: 'Sets stock to an absolute level. A reason is required for the audit trail.' },
};

const TYPE_BADGE = {
  SALE: 'badge-pending', STOCK_IN: 'badge-active', STOCK_OUT: 'badge-processing',
  RETURN: 'badge-shipped', ADJUSTMENT: 'badge-processing', OPENING_BALANCE: 'badge-shipped',
};

const stockStatus = (q) => q === 0
  ? { text: 'Out of Stock', className: 'bg-danger' }
  : q <= 5 ? { text: 'Low Stock', className: 'bg-warning text-dark' }
  : { text: 'In Stock', className: 'bg-success' };

export default function AdminInventory() {
  const [products, setProducts] = useState([]);
  const [history, setHistory]   = useState([]);
  const [loading, setLoading]   = useState(true);
  const [error, setError]       = useState('');
  const [op, setOp]             = useState('stock-in');
  const [form, setForm]         = useState({ productId: '', quantity: '', reason: '' });
  const [saving, setSaving]     = useState(false);
  const [formError, setFormError] = useState('');
  const [historyFilter, setHistoryFilter] = useState('');

  const load = useCallback(async () => {
    setError('');
    try {
      const [p, h] = await Promise.all([inventory.getProducts(), inventory.getAll()]);
      setProducts(p.data || []);
      setHistory(h.data || []);
    } catch (err) {
      setError(getApiError(err, 'Failed to load inventory').message);
    } finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  const reload = () => { setLoading(true); load(); };

  const selected = useMemo(() => products.find(p => String(p.id) === String(form.productId)), [products, form.productId]);
  const cfg = OPERATIONS[op];

  const submit = async (e) => {
    e.preventDefault();
    setFormError('');
    if (!e.target.checkValidity()) { e.target.classList.add('was-validated'); return; }
    setSaving(true);
    try {
      await cfg.call({
        productId: Number(form.productId),
        quantity: Number(form.quantity),
        reason: form.reason.trim(),
      });
      showToast(`${cfg.label} recorded for ${selected?.name || 'product'}`);
      setForm({ ...form, quantity: '', reason: '' });
      e.target.classList.remove('was-validated');
      await load();
    } catch (err) {
      const info = getApiError(err, 'Inventory update failed');
      const msg = info.status === 409 && info.code === 'INSUFFICIENT_STOCK' && info.data
        ? `${info.message} (available: ${info.data.available ?? '?'}, requested: ${info.data.requested ?? '?'})`
        : info.message;
      setFormError(msg);
      showToast(msg, true);
    } finally { setSaving(false); }
  };

  const shownHistory = history
    .filter(t => !historyFilter || String(t.productId) === historyFilter)
    .slice(0, 200);

  return (
    <AdminLayout title="Inventory" subtitle="Monitor stock and record stock movements">
      <div className="container-fluid p-4">
        <div className="d-flex justify-content-between align-items-center mb-4">
          <div>
            <h5 className="fw-bold mb-1">Inventory Management</h5>
            <p className="text-muted small mb-0">Every change is written to the stock ledger below.</p>
          </div>
          <button type="button" className="btn btn-dark" onClick={reload}>
            <i className="bi bi-arrow-clockwise me-2" aria-hidden="true"></i>Refresh
          </button>
        </div>

        <AsyncState loading={loading} error={error} onRetry={reload} loadingText="Loading inventory...">
          <div className="row g-4 mb-4">
            <div className="col-lg-4">
              <div className="admin-card h-100">
                <h6 className="fw-bold mb-3">Record stock movement</h6>
                <form onSubmit={submit} noValidate>
                  <div className="mb-3">
                    <label htmlFor="inv-op" className="form-label small fw-semibold">Operation</label>
                    <select id="inv-op" className="form-select" value={op} onChange={e => { setOp(e.target.value); setFormError(''); }}>
                      {Object.entries(OPERATIONS).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
                    </select>
                    <div className="form-text">{cfg.help}</div>
                  </div>
                  <div className="mb-3">
                    <label htmlFor="inv-product" className="form-label small fw-semibold">Product</label>
                    <select id="inv-product" className="form-select" required value={form.productId}
                      onChange={e => setForm({ ...form, productId: e.target.value })}>
                      <option value="">Select a product...</option>
                      {products.map(p => <option key={p.id} value={p.id}>{p.name} (stock {p.quantity ?? 0})</option>)}
                    </select>
                    <div className="invalid-feedback">Choose a product.</div>
                  </div>
                  <div className="mb-3">
                    <label htmlFor="inv-qty" className="form-label small fw-semibold">{cfg.qtyLabel}</label>
                    <input id="inv-qty" type="number" className="form-control" required step={1}
                      min={op === 'adjust' ? 0 : 1} value={form.quantity}
                      onChange={e => setForm({ ...form, quantity: e.target.value })} />
                    <div className="invalid-feedback">{op === 'adjust' ? 'Enter 0 or more.' : 'Enter at least 1.'}</div>
                    {selected && <div className="form-text">Current stock: <strong>{selected.quantity ?? 0}</strong></div>}
                  </div>
                  <div className="mb-3">
                    <label htmlFor="inv-reason" className="form-label small fw-semibold">Reason</label>
                    <input id="inv-reason" type="text" className="form-control" required maxLength={255}
                      placeholder="e.g. Supplier delivery PO-1042" value={form.reason}
                      onChange={e => setForm({ ...form, reason: e.target.value })} />
                    <div className="invalid-feedback">A reason is required.</div>
                  </div>
                  {formError && <div className="alert alert-danger py-2 small" role="alert">{formError}</div>}
                  <button type="submit" className="btn btn-primary w-100" disabled={saving}>
                    {saving ? <><span className="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Saving...</> : `Record ${cfg.label}`}
                  </button>
                </form>
              </div>
            </div>

            <div className="col-lg-8">
              <div className="admin-card h-100">
                <h6 className="fw-bold mb-3">Current stock</h6>
                <div className="table-responsive" style={{ maxHeight: 420 }}>
                  <table className="table table-admin align-middle mb-0">
                    <thead>
                      <tr><th>ID</th><th>Product</th><th>Category</th><th>Price</th><th>Stock</th><th>Status</th></tr>
                    </thead>
                    <tbody>
                      {products.length === 0 && <tr><td colSpan={6} className="text-center text-muted py-4">No products found.</td></tr>}
                      {products.map(p => {
                        const q = Number(p.quantity || 0);
                        const st = stockStatus(q);
                        return (
                          <tr key={p.id}>
                            <td>#{p.id}</td>
                            <td className="fw-semibold">{p.name}</td>
                            <td>{p.category || '—'}</td>
                            <td>{money(p.price)}</td>
                            <td><strong>{q}</strong></td>
                            <td><span className={`badge ${st.className}`}>{st.text}</span></td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          </div>

          <div className="admin-card">
            <div className="d-flex justify-content-between align-items-center flex-wrap gap-2 mb-3">
              <h6 className="fw-bold mb-0">Stock history ({history.length})</h6>
              <div>
                <label htmlFor="inv-hist-filter" className="visually-hidden">Filter history by product</label>
                <select id="inv-hist-filter" className="form-select form-select-sm w-auto" value={historyFilter}
                  onChange={e => setHistoryFilter(e.target.value)}>
                  <option value="">All products</option>
                  {products.map(p => <option key={p.id} value={p.id}>{p.name}</option>)}
                </select>
              </div>
            </div>
            <div className="table-responsive">
              <table className="table table-admin align-middle mb-0">
                <thead>
                  <tr><th>When</th><th>Product</th><th>Type</th><th className="text-end">Qty</th><th className="text-end">Before → After</th><th>Reason</th><th>Order</th></tr>
                </thead>
                <tbody>
                  {shownHistory.length === 0 && <tr><td colSpan={7} className="text-center text-muted py-4">No stock movements yet.</td></tr>}
                  {shownHistory.map(t => (
                    <tr key={t.id}>
                      <td className="small">{t.createdAt ? new Date(t.createdAt).toLocaleString('en-IN') : '—'}</td>
                      <td className="small fw-semibold">{t.productName || `#${t.productId}`}</td>
                      <td><span className={`badge-status ${TYPE_BADGE[t.type] || 'badge-processing'}`}>{String(t.type).replace('_', ' ')}</span></td>
                      <td className="text-end">{t.quantity}</td>
                      <td className="text-end small">{t.previousQuantity} → <strong>{t.newQuantity}</strong></td>
                      <td className="small">{t.reason || '—'}</td>
                      <td className="small">{t.orderId ? `#${t.orderId}` : '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            {history.length > shownHistory.length && !historyFilter && (
              <p className="small text-muted mt-2 mb-0">Showing the latest {shownHistory.length} of {history.length} entries.</p>
            )}
          </div>
        </AsyncState>
      </div>
    </AdminLayout>
  );
}
