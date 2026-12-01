import { useEffect, useRef, useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { cart as cartApi, orders as ordersApi, getApiError } from '../services/api';
import { useCommerce } from '../context/CommerceContext';
import { CheckoutDraft, money, showToast } from '../utils/helpers';

const fmtNumber = (v) => v.replace(/\D/g, '').slice(0, 16).replace(/(.{4})/g, '$1 ').trim();
const fmtExpiry = (v) => { const d = v.replace(/\D/g, '').slice(0, 4); return d.length >= 3 ? d.slice(0, 2) + '/' + d.slice(2) : d; };

export default function Payment() {
  const draft = CheckoutDraft.get();
  const valid = draft && draft.checkoutKey && draft.shippingAddress && (draft.paymentMethod === 'CARD' || draft.paymentMethod === 'UPI');
  if (!valid) return <Navigate to="/checkout" replace />;
  return <PaymentInner draft={draft} />;
}

function PaymentInner({ draft }) {
  const method = draft.paymentMethod;
  // Card / UPI inputs live only in this component's state. They are never sent to the API.
  const [card, setCard] = useState({ number: '', name: '', expiry: '', cvv: '' });
  const [upiId, setUpiId] = useState('');
  const [flipped, setFlipped] = useState(false);
  const [total, setTotal] = useState(null);
  const [placing, setPlacing] = useState(false);
  const submitting = useRef(false);
  const nav = useNavigate();
  const { setCartCount } = useCommerce();

  useEffect(() => {
    cartApi.summary().then(r => setTotal(r.data.total)).catch(() => setTotal(null));
  }, []);

  const submit = async (e) => {
    e.preventDefault();
    if (submitting.current) return;
    if (!e.target.checkValidity()) {
      e.target.classList.add('was-validated');
      showToast(method === 'CARD' ? 'Please check your card details' : 'Please enter a valid UPI ID', true);
      return;
    }
    submitting.current = true;
    setPlacing(true);
    try {
      const r = await ordersApi.place({
        shippingAddress: draft.shippingAddress,
        paymentMethod: method,
        checkoutKey: draft.checkoutKey,
      });
      setCard({ number: '', name: '', expiry: '', cvv: '' });
      setUpiId('');
      CheckoutDraft.clear();
      setCartCount(0);
      nav(`/order-confirmation/${r.data.order.id}`, { replace: true });
    } catch (err) {
      showToast(getApiError(err, 'Could not place your order.').message, true);
      submitting.current = false;
      setPlacing(false);
    }
  };

  const digits = card.number.replace(/\s/g, '');
  const displayNumber = digits ? '•••• •••• •••• ' + digits.slice(-4).padStart(4, '•') : '•••• •••• •••• ••••';

  return (
    <div className="container py-4">
      <div className="steps-track">
        <div className="step-item done"><div className="step-circle"><i className="bi bi-check-lg"></i></div><span className="label">Cart</span></div>
        <div className="step-item done"><div className="step-circle"><i className="bi bi-check-lg"></i></div><span className="label">Shipping</span></div>
        <div className="step-item active"><div className="step-circle">3</div><span className="label">Payment</span></div>
        <div className="step-item"><div className="step-circle">4</div><span className="label">Confirmation</span></div>
      </div>

      <div className="alert alert-warning d-flex gap-2 align-items-start" role="note">
        <i className="bi bi-info-circle-fill mt-1" aria-hidden="true"></i>
        <div>
          <strong>Payment simulation.</strong> This is a DS5003 course demo. No real payment is processed and no card or UPI
          details are sent to or stored by the server. Do not enter real card details.
        </div>
      </div>

      <div className="row g-4 justify-content-center">
        <div className="col-lg-5">
          {method === 'CARD' && (
            <div className={`credit-card-preview${flipped ? ' flipped' : ''}`} aria-hidden="true">
              <div className="d-flex justify-content-between align-items-start">
                <div className="cc-chip"></div>
                <i className="bi bi-wifi fs-5" style={{ transform: 'rotate(90deg)' }}></i>
              </div>
              <div className="cc-number">{displayNumber}</div>
              <div className="cc-row">
                <div>Card Holder<strong>{card.name.toUpperCase() || 'YOUR NAME'}</strong></div>
                <div>Expires<strong>{card.expiry || 'MM/YY'}</strong></div>
              </div>
            </div>
          )}
          <div className="filter-card">
            <h6 className="mb-3">Total Payable</h6>
            <h3 className="text-violet">{total != null ? money(total, { decimals: true }) : '—'}</h3>
            <p className="text-muted small mb-2">Final amount is calculated by the server when the order is placed.</p>
            <Link to="/checkout" className="small">Change payment method or address</Link>
          </div>
        </div>

        <div className="col-lg-6">
          {method === 'CARD' ? (
            <div className="filter-card">
              <h5 className="mb-4"><i className="bi bi-credit-card-2-front me-2 text-violet" aria-hidden="true"></i>Card Details (simulation)</h5>
              <form onSubmit={submit} noValidate autoComplete="off">
                <div className="mb-3">
                  <label htmlFor="cc-number" className="form-label small fw-semibold">Card Number</label>
                  <input id="cc-number" type="text" inputMode="numeric" className="form-control" placeholder="1234 5678 9012 3456" maxLength={19}
                    required pattern="[0-9\s]{19}" value={card.number}
                    onChange={e => setCard({ ...card, number: fmtNumber(e.target.value) })} />
                  <div className="invalid-feedback">Enter a valid 16-digit card number.</div>
                </div>
                <div className="mb-3">
                  <label htmlFor="cc-name" className="form-label small fw-semibold">Card Holder Name</label>
                  <input id="cc-name" type="text" className="form-control" placeholder="As shown on card" required value={card.name}
                    onChange={e => setCard({ ...card, name: e.target.value })} />
                  <div className="invalid-feedback">Card holder name is required.</div>
                </div>
                <div className="row g-3 mb-4">
                  <div className="col-6">
                    <label htmlFor="cc-expiry" className="form-label small fw-semibold">Expiry Date</label>
                    <input id="cc-expiry" type="text" inputMode="numeric" className="form-control" placeholder="MM/YY" maxLength={5}
                      required pattern="(0[1-9]|1[0-2])\/[0-9]{2}" value={card.expiry}
                      onChange={e => setCard({ ...card, expiry: fmtExpiry(e.target.value) })} />
                    <div className="invalid-feedback">Use MM/YY format.</div>
                  </div>
                  <div className="col-6">
                    <label htmlFor="cc-cvv" className="form-label small fw-semibold">CVV</label>
                    <input id="cc-cvv" type="password" inputMode="numeric" className="form-control" placeholder="123" maxLength={3}
                      required pattern="[0-9]{3}" value={card.cvv}
                      onChange={e => setCard({ ...card, cvv: e.target.value.replace(/\D/g, '').slice(0, 3) })}
                      onFocus={() => setFlipped(true)} onBlur={() => setFlipped(false)} />
                    <div className="invalid-feedback">Enter a valid 3-digit CVV.</div>
                  </div>
                </div>
                <button type="submit" className="btn btn-coral btn-lg w-100" disabled={placing}>
                  {placing
                    ? <><span className="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Placing order...</>
                    : <><i className="bi bi-bag-check me-1" aria-hidden="true"></i> Place Order (Simulated Payment)</>}
                </button>
              </form>
            </div>
          ) : (
            <div className="filter-card">
              <h5 className="mb-4"><i className="bi bi-phone me-2 text-violet" aria-hidden="true"></i>UPI Payment (simulation)</h5>
              <form onSubmit={submit} noValidate autoComplete="off">
                <div className="mb-4">
                  <label htmlFor="upi-id" className="form-label small fw-semibold">UPI ID</label>
                  <input id="upi-id" type="text" className="form-control" placeholder="name@bank" required
                    pattern="[A-Za-z0-9._\-]{2,256}@[A-Za-z]{2,64}" value={upiId}
                    onChange={e => setUpiId(e.target.value.trim())} />
                  <div className="invalid-feedback">Enter a UPI ID like name@bank.</div>
                  <div className="form-text">No payment request is sent. The order is recorded with a simulated payment status.</div>
                </div>
                <button type="submit" className="btn btn-coral btn-lg w-100" disabled={placing}>
                  {placing
                    ? <><span className="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Placing order...</>
                    : <><i className="bi bi-bag-check me-1" aria-hidden="true"></i> Place Order (Simulated Payment)</>}
                </button>
              </form>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
