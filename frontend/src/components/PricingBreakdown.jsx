import { money } from '../utils/helpers';

/** Renders server-calculated pricing from an OrderResponse (subtotal/shipping/tax/totalAmount). */
export default function PricingBreakdown({ order, totalLabel = 'Total' }) {
  const d = { decimals: true };
  return (
    <>
      <div className="summary-row"><span>Subtotal</span><span>{money(order.subtotal, d)}</span></div>
      <div className="summary-row"><span>Shipping</span><span>{Number(order.shipping) === 0 ? 'Free' : money(order.shipping, d)}</span></div>
      <div className="summary-row"><span>Tax</span><span>{money(order.tax, d)}</span></div>
      <div className="summary-row total"><span>{totalLabel}</span><span>{money(order.totalAmount, d)}</span></div>
    </>
  );
}
