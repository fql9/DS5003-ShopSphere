import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { cart as cartApi, orders as ordersApi, getApiError } from '../services/api';
import { useCommerce } from '../context/CommerceContext';
import AsyncState from '../components/AsyncState';
import { CheckoutDraft, money, showToast } from '../utils/helpers';

const EMPTY_FORM = { name: '', phone: '', address: '', city: '', state: '', pincode: '' };
const METHODS = [
  ['CARD', 'bi-credit-card-2-front', 'Credit / Debit Card', 'Simulated payment'],
  ['UPI',  'bi-phone',               'UPI',                 'Simulated payment'],
  ['COD',  'bi-cash-stack',          'Cash on Delivery',    'Pay when your order arrives'],
];

export default function Checkout() {
  const initial = useRef(CheckoutDraft.ensure());
  const [summary, setSummary]     = useState(null);
  const [loading, setLoading]     = useState(true);
  const [error, setError]         = useState('');
  const [form, setForm]           = useState(initial.current.form || EMPTY_FORM);
  const [payMethod, setPayMethod] = useState(initial.current.paymentMethod || 'CARD');
  const [placing, setPlacing]     = useState(false);
  const submitting = useRef(false);
  const formRef = useRef(null);
  const nav = useNavigate();
  const { setCartCount } = useCommerce();

  const load = async () => {
    setLoading(true); setError('');
    try {
      const r = await cartApi.summary();
      if (!(r.data.items || []).length) { nav('/cart', { replace: true }); return; }
      setSummary(r.data);
    } catch (err) {
      setError(getApiError(err, 'Failed to load your cart.').message);
    } finally { setLoading(false); }
  };
  useEffect(() => { load(); }, []); // eslint-disable-line react-hooks/exhaustive-deps

  const f = (k) => ({ value: form[k], onChange: e => setForm({ ...form, [k]: e.target.value }) });

  const saveDraft = () => {
    const shippingAddress = [form.name, form.phone, form.address, form.city, form.state, form.pincode].join(', ');
    const draft = { ...CheckoutDraft.ensure(), form, paymentMethod: payMethod, shippingAddress };
    CheckoutDraft.save(draft);
    return draft;
  };

  const validate = () => {
    const formEl = formRef.current;
    if (!formEl.checkValidity()) {
      formEl.classList.add('was-validated');
      showToast('Please fill in all shipping details correctly', true);
      formEl.querySelector(':invalid')?.focus();
      return false;
    }
    return true;
  };

  const placeCod = async (draft) => {
    if (submitting.current) return;
    submitting.current = true;
    setPlacing(true);
    try {
      const r = await ordersApi.place({
        shippingAddress: draft.shippingAddress,
        paymentMethod: 'COD',
        checkoutKey: draft.checkoutKey,
      });
      CheckoutDraft.clear();
      setCartCount(0);
      nav(`/order-confirmation/${r.data.order.id}`, { replace: true });
    } catch (err) {
      showToast(getApiError(err, 'Could not place your order.').message, true);
      submitting.current = false;
      setPlacing(false);
    }
  };

  const onContinue = () => {
    if (!validate()) return;
    const draft = saveDraft();
    if (payMethod === 'COD') placeCod(draft);
    else nav('/payment');
  };

  const items = summary?.items || [];

  return (
    <div className="container py-4">
      <div className="steps-track">
        <div className="step-item done"><div className="step-circle"><i className="bi bi-check-lg"></i></div><span className="label">Cart</span></div>
        <div className="step-item active"><div className="step-circle">2</div><span className="label">Shipping</span></div>
        <div className="step-item"><div className="step-circle">3</div><span className="label">Payment</span></div>
        <div className="step-item"><div className="step-circle">4</div><span className="label">Confirmation</span></div>
      </div>

      <AsyncState loading={loading} error={error} onRetry={load} loadingText="Preparing checkout...">
        {summary && (
          <div className="row g-4">
            <div className="col-lg-7">
              <div className="filter-card mb-4">
                <h5 className="mb-3"><i className="bi bi-truck me-2 text-violet" aria-hidden="true"></i>Shipping Details</h5>
                <form ref={formRef} className="row g-3" noValidate onSubmit={e => e.preventDefault()}>
                  <div className="col-md-6">
                    <label htmlFor="ck-name" className="form-label small fw-semibold">Full Name</label>
                    <input id="ck-name" type="text" autoComplete="name" className="form-control" placeholder="Enter your full name" required minLength={3} {...f('name')} />
                    <div className="invalid-feedback">Please enter your full name.</div>
                  </div>
                  <div className="col-md-6">
                    <label htmlFor="ck-phone" className="form-label small fw-semibold">Phone Number</label>
                    <input id="ck-phone" type="tel" autoComplete="tel" className="form-control" placeholder="10-digit mobile number" pattern="[0-9]{10}" required {...f('phone')} />
                    <div className="invalid-feedback">Enter a valid 10-digit phone number.</div>
                  </div>
                  <div className="col-12">
                    <label htmlFor="ck-address" className="form-label small fw-semibold">Address</label>
                    <input id="ck-address" type="text" autoComplete="street-address" className="form-control" placeholder="House no, street, area" required {...f('address')} />
                    <div className="invalid-feedback">Please enter your address.</div>
                  </div>
                  <div className="col-md-5">
                    <label htmlFor="ck-city" className="form-label small fw-semibold">City</label>
                    <input id="ck-city" type="text" autoComplete="address-level2" className="form-control" placeholder="City" required {...f('city')} />
                    <div className="invalid-feedback">Please enter your city.</div>
                  </div>
                  <div className="col-md-4">
                    <label htmlFor="ck-state" className="form-label small fw-semibold">State</label>
                    <input id="ck-state" type="text" autoComplete="address-level1" className="form-control" placeholder="State" required {...f('state')} />
                    <div className="invalid-feedback">Please enter your state.</div>
                  </div>
                  <div className="col-md-3">
                    <label htmlFor="ck-pin" className="form-label small fw-semibold">PIN Code</label>
                    <input id="ck-pin" type="text" autoComplete="postal-code" className="form-control" placeholder="6-digit PIN" pattern="[0-9]{6}" required {...f('pincode')} />
                    <div className="invalid-feedback">Enter a valid 6-digit PIN.</div>
                  </div>
                </form>
              </div>

              <fieldset className="filter-card">
                <legend className="h5 mb-3"><i className="bi bi-credit-card me-2 text-violet" aria-hidden="true"></i>Payment Method</legend>
                {METHODS.map(([m, ico, label, hint]) => (
                  <div key={m} className={`payment-method-card mb-2${payMethod === m ? ' active' : ''}`}>
                    <div className="form-check mb-0">
                      <input className="form-check-input" type="radio" name="paymentMethod" id={`pay-${m}`}
                        value={m} checked={payMethod === m} onChange={() => setPayMethod(m)} />
                      <label className="form-check-label w-100" htmlFor={`pay-${m}`} style={{ cursor: 'pointer' }}>
                        <i className={`bi ${ico} me-2`} aria-hidden="true"></i>{label}
                        <span className="d-block small text-muted">{hint}</span>
                      </label>
                    </div>
                  </div>
                ))}
                <p className="small text-muted mt-2 mb-0">
                  DS5003 course demo: card and UPI payments are simulated and no money is charged.
                </p>
              </fieldset>
            </div>

            <div className="col-lg-5">
              <div className="summary-card">
                <h5 className="mb-3">Order Summary</h5>
                <div className="mb-3">
                  {items.map(i => (
                    <div key={i.cartId} className="d-flex justify-content-between small mb-2">
                      <span>{i.productName} <span className="text-muted">×{i.quantity}</span></span>
                      <span className="fw-semibold">{money(i.lineTotal ?? Number(i.price) * i.quantity)}</span>
                    </div>
                  ))}
                </div>
                <div className="summary-row"><span>Subtotal</span><span>{money(summary.subtotal, { decimals: true })}</span></div>
                <div className="summary-row"><span>Shipping</span><span>{Number(summary.shipping) === 0 ? 'FREE' : money(summary.shipping, { decimals: true })}</span></div>
                <div className="summary-row"><span>Tax</span><span>{money(summary.tax, { decimals: true })}</span></div>
                <div className="summary-row total"><span>Total</span><span>{money(summary.total, { decimals: true })}</span></div>

                <button type="button" className="btn btn-coral btn-lg w-100 mt-3" onClick={onContinue} disabled={placing}>
                  {placing
                    ? <><span className="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Placing order...</>
                    : payMethod === 'COD'
                      ? <>Place Order (Cash on Delivery)</>
                      : <>Continue to Payment <i className="bi bi-arrow-right ms-1"></i></>}
                </button>
                <Link to="/cart" className="btn btn-link w-100 mt-1">Back to cart</Link>
              </div>
            </div>
          </div>
        )}
      </AsyncState>
    </div>
  );
}
