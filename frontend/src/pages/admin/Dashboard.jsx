import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { admin, getApiError } from '../../services/api';
import AsyncState from '../../components/AsyncState';
import { money, statusBadgeClass } from '../../utils/helpers';
import AdminLayout from './AdminLayout';

const RANGES = [
  { value: '7d',   label: 'Last 7 Days' },
  { value: '30d',  label: 'Last 30 Days' },
  { value: 'year', label: 'This Year' },
];

// Wait for Chart.js to load (it's a deferred script in index.html)
function waitForChart(cb, retries = 20) {
  if (typeof window.Chart !== 'undefined') { cb(); return () => {}; }
  let t;
  const tick = (n) => {
    if (typeof window.Chart !== 'undefined') { cb(); return; }
    if (n <= 0) return;
    t = setTimeout(() => tick(n - 1), 200);
  };
  tick(retries);
  return () => clearTimeout(t);
}

export default function Dashboard() {
  const [range, setRange]     = useState('7d');
  const [data, setData]       = useState(null);
  const [recent, setRecent]   = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError]     = useState('');
  const lineRef = useRef(null);
  const pieRef  = useRef(null);

  const load = useCallback(async () => {
    setLoading(true); setError('');
    try {
      const [d, o] = await Promise.all([admin.dashboard(range), admin.orders()]);
      setData(d.data);
      setRecent([...(o.data || [])].sort((a, b) => b.id - a.id).slice(0, 5));
    } catch (err) {
      setError(getApiError(err, 'Failed to load dashboard').message);
    } finally { setLoading(false); }
  }, [range]);

  useEffect(() => { load(); }, [load]);

  // Charts
  useEffect(() => {
    if (!data) return undefined;
    let line, pie;
    const cancel = waitForChart(() => {
      if (lineRef.current) {
        const daily = data.dailyRevenue || [];
        line = new window.Chart(lineRef.current, {
          type: 'line',
          data: {
            labels: daily.length ? daily.map(d => d.date) : ['No data'],
            datasets: [{
              label: 'Delivered revenue (₹)',
              data: daily.length ? daily.map(d => Number(d.revenue)) : [0],
              borderColor: '#C9A24B', backgroundColor: 'rgba(201,162,75,0.12)',
              fill: true, tension: 0.4, pointRadius: 4, pointBackgroundColor: '#C9A24B'
            }]
          },
          options: {
            plugins: { legend: { display: false } },
            scales: { y: { beginAtZero: true, grid: { color: '#F8F7F5' } }, x: { grid: { display: false } } }
          }
        });
      }
      const cats = data.categoryRevenue || [];
      if (pieRef.current && cats.length) {
        pie = new window.Chart(pieRef.current, {
          type: 'doughnut',
          data: {
            labels: cats.map(c => c.category),
            datasets: [{ data: cats.map(c => Number(c.revenue)), backgroundColor: ['#0B0B0C', '#C9A24B', '#9C7A2E', '#85807A'], borderWidth: 0 }]
          },
          options: { plugins: { legend: { position: 'bottom' } }, cutout: '65%' }
        });
      }
    });
    return () => { cancel(); line?.destroy(); pie?.destroy(); };
  }, [data]);

  const cards = data ? [
    { label: 'Delivered Revenue',   value: money(data.deliveredRevenue), icon: 'bi-currency-rupee', bg: 'var(--warn)', hint: 'Delivered orders only' },
    { label: 'Total Orders',        value: data.totalOrders,             icon: 'bi-receipt-cutoff', bg: 'var(--success)', hint: `${data.cancelledOrders} cancelled` },
    { label: 'Customers',           value: data.totalCustomers,          icon: 'bi-people-fill',    bg: 'var(--coral)' },
    { label: 'Products',            value: data.totalProducts,           icon: 'bi-box-seam-fill',  bg: 'var(--violet)', hint: `${data.lowStockProducts} low stock` },
  ] : [];

  const statusEntries = Object.entries(data?.ordersByStatus || {});
  const rangeLabel = RANGES.find(r => r.value === range)?.label;

  return (
    <AdminLayout title="Dashboard" subtitle="Store performance for the selected period.">
      <AsyncState loading={loading && !data} error={error} onRetry={load} loadingText="Loading dashboard...">
        {data && (
          <>
            <div className="d-flex justify-content-end align-items-center gap-2 mb-3">
              <label htmlFor="dash-range" className="small fw-semibold mb-0">Period</label>
              <select id="dash-range" className="form-select form-select-sm w-auto" value={range}
                onChange={e => setRange(e.target.value)} disabled={loading}>
                {RANGES.map(r => <option key={r.value} value={r.value}>{r.label}</option>)}
              </select>
              {loading && <span className="spinner-border spinner-border-sm" role="status" aria-label="Refreshing"></span>}
            </div>

            <div className="row g-4 mb-4">
              {cards.map(c => (
                <div key={c.label} className="col-md-6 col-xl-3">
                  <div className="stat-card">
                    <div className="stat-icon" style={{ background: c.bg }}><i className={`bi ${c.icon}`} aria-hidden="true"></i></div>
                    <div className="stat-num">{typeof c.value === 'number' ? c.value.toLocaleString('en-IN') : c.value}</div>
                    <div className="stat-label">{c.label}</div>
                    {c.hint && <div className="small text-muted">{c.hint}</div>}
                  </div>
                </div>
              ))}
            </div>

            <div className="row g-4 mb-4">
              <div className="col-lg-8">
                <div className="admin-card h-100">
                  <div className="d-flex justify-content-between align-items-center mb-3">
                    <h6 className="fw-bold mb-0">Delivered Revenue — {rangeLabel}</h6>
                    <span className="small text-muted">Booked (non-cancelled): {money(data.bookedRevenue)}</span>
                  </div>
                  <canvas ref={lineRef} height={120} role="img" aria-label="Delivered revenue over time"></canvas>
                </div>
              </div>
              <div className="col-lg-4">
                <div className="admin-card h-100">
                  <h6 className="fw-bold mb-3">Revenue by Category</h6>
                  {(data.categoryRevenue || []).length === 0
                    ? <p className="text-muted small">No sales in this period.</p>
                    : <canvas ref={pieRef} height={180} role="img" aria-label="Revenue by category"></canvas>}
                  <ul className="list-unstyled small mt-3 mb-0">
                    {(data.categoryRevenue || []).map(c => (
                      <li key={c.category} className="d-flex justify-content-between">
                        <span>{c.category} <span className="text-muted">({c.unitsSold} units)</span></span>
                        <span className="fw-semibold">{money(c.revenue)}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              </div>
            </div>

            {statusEntries.length > 0 && (
              <div className="admin-card mb-4">
                <h6 className="fw-bold mb-3">Orders by Status — {rangeLabel}</h6>
                <div className="d-flex flex-wrap gap-3">
                  {statusEntries.map(([status, count]) => (
                    <div key={status} className="d-flex align-items-center gap-2">
                      <span className={`badge-status ${statusBadgeClass(status)}`}>{status}</span>
                      <strong>{count}</strong>
                    </div>
                  ))}
                </div>
              </div>
            )}

            <div className="admin-card">
              <div className="d-flex justify-content-between align-items-center mb-3">
                <h6 className="fw-bold mb-0">Recent Orders</h6>
                <Link to="/admin/orders" className="small text-violet fw-semibold">View All <i className="bi bi-arrow-right" aria-hidden="true"></i></Link>
              </div>
              <div className="table-responsive">
                <table className="table table-admin mb-0">
                  <thead>
                    <tr><th>Order ID</th><th>Customer</th><th>Amount</th><th>Payment</th><th>Status</th><th>Date</th></tr>
                  </thead>
                  <tbody>
                    {recent.length === 0 && <tr><td colSpan={6} className="text-center text-muted py-3">No orders yet.</td></tr>}
                    {recent.map(o => (
                      <tr key={o.id}>
                        <td className="fw-semibold">#{o.id}</td>
                        <td>{o.customerName || `User #${o.userId}`}</td>
                        <td>{money(o.totalAmount, { decimals: true })}</td>
                        <td><span className="badge-status badge-paid">{o.paymentMethod || '—'}</span></td>
                        <td><span className={`badge-status ${statusBadgeClass(o.status)}`}>{o.status}</span></td>
                        <td>{o.orderDate ? new Date(o.orderDate).toLocaleDateString('en-IN') : '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </>
        )}
      </AsyncState>
    </AdminLayout>
  );
}
