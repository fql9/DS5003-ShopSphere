import { useEffect, useRef, useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { cart as cartApi, orders as ordersApi, getApiError } from '../services/api';
import { useCommerce } from '../context/CommerceContext';
import { CheckoutDraft, money, showToast } from '../utils/helpers';

export default function Payment() {
  const draft = CheckoutDraft.get();
  const valid = draft && draft.checkoutKey && draft.shippingAddress && (draft.paymentMethod === 'CARD' || draft.paymentMethod === 'UPI');
  if (!valid) return <Navigate to="/checkout" replace />;
  return <PaymentInner draft={draft} />;
}

function PaymentInner({ draft }) {
  const method = draft.paymentMethod;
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
    submitting.current = true;
    setPlacing(true);
    try {
      const r = await ordersApi.place({
        shippingAddress: draft.shippingAddress,
        paymentMethod: method,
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
          <strong>Payment simulation.</strong> This DS5003 course demo does not request card numbers, CVVs, expiry dates or
          UPI IDs. No real payment is processed.
        </div>
      </div>

      <div className="row g-4 justify-content-center">
        <div className="col-lg-5">
          <div className="filter-card">
            <h6 className="mb-3">Total Payable</h6>
            <h3 className="text-violet">{total != null ? money(total, { decimals: true }) : '—'}</h3>
            <p className="text-muted small mb-2">Final amount is calculated by the server when the order is placed.</p>
            <Link to="/checkout" className="small">Change payment method or address</Link>
          </div>
        </div>

        <div className="col-lg-6">
          <div className="filter-card">
            <h5 className="mb-3">
              <i className={`bi ${method === 'CARD' ? 'bi-credit-card-2-front' : 'bi-phone'} me-2 text-violet`} aria-hidden="true"></i>
              {method === 'CARD' ? 'Card Payment Simulation' : 'UPI Payment Simulation'}
            </h5>
            <p className="text-muted">
              Confirming this demo records the order with payment status <strong>SIMULATED</strong>. It does not contact a
              payment processor or collect any payment credential.
            </p>
            <div className="alert alert-light border small" role="note">
              Only the selected method ({method}) is sent to the backend with the shipping address and checkout key.
            </div>
            <form onSubmit={submit}>
              <button type="submit" className="btn btn-coral btn-lg w-100" disabled={placing}>
                {placing
                  ? <><span className="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Placing order...</>
                  : <><i className="bi bi-bag-check me-1" aria-hidden="true"></i> Place Order (Simulated Payment)</>}
              </button>
            </form>
          </div>
        </div>
      </div>
    </div>
  );
}
