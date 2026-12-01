import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useCommerce } from '../context/CommerceContext';
import { cart, getApiError } from '../services/api';
import { showToast } from '../utils/helpers';

export default function ProductCard({ p }) {
  const { user } = useAuth();
  const { isWishlisted, toggleWishlist: toggle, refreshCart } = useCommerce();
  const nav = useNavigate();
  const loc = useLocation();
  const wishlisted = isWishlisted(p.id);
  const off = p.mrp ? Math.round((1 - p.price / p.mrp) * 100) : 0;

  const addToCart = async (e) => {
    e.preventDefault();
    if (!user) {
      showToast('Please log in to add to cart', true);
      nav('/login', { state: { from: loc.pathname + loc.search } });
      return;
    }
    try { await cart.add(p.id, 1); showToast('Added to cart!'); refreshCart(); }
    catch (err) { showToast(getApiError(err, 'Failed to add to cart').message, true); }
  };

  const toggleWishlist = (e) => {
    e.preventDefault();
    showToast(toggle(p) ? 'Added to wishlist!' : 'Removed from wishlist');
  };

  return (
    <div className="col-6 col-md-4 col-lg-3 reveal">
      <div className="product-card">
        <Link to={`/products/${p.id}`} className="product-img-wrap d-block">
          {off > 0 && <div className="product-badge">{off}% off</div>}
          <img src={p.img} alt={p.name} loading="lazy" />
        </Link>

        {/* Heart wishlist button */}
        <button
          className={`wishlist-btn${wishlisted ? ' is-active' : ''}`}
          type="button"
          aria-label={wishlisted ? 'Remove from wishlist' : 'Add to wishlist'}
          aria-pressed={wishlisted}
          title={wishlisted ? 'Remove from wishlist' : 'Add to wishlist'}
          onClick={toggleWishlist}>
          <i className={`bi bi-heart${wishlisted ? '-fill' : ''}`} aria-hidden="true"></i>
        </button>

        <div className="p-3">
          <div className="product-cat">{p.category}</div>
          <Link to={`/products/${p.id}`}>
            <div className="product-name">{p.name}</div>
          </Link>
          <div className="d-flex align-items-center gap-2 flex-wrap mt-1">
            <span className="price-now">₹{p.price.toLocaleString('en-IN')}</span>
            {p.mrp && (
              <>
                <span className="price-mrp">₹{p.mrp.toLocaleString('en-IN')}</span>
                <span className="price-off">{off}% off</span>
              </>
            )}
          </div>
          <div className="qty-left mt-1">
            {p.qty <= 0 ? 'Out of stock' : p.qty < 15 ? `Only ${p.qty} left!` : 'In stock'}
          </div>
          <button
            type="button"
            className="btn btn-primary w-100 mt-2 btn-sm-pill"
            disabled={p.qty <= 0}
            onClick={addToCart}>
            <i className="bi bi-cart-plus me-1"></i>
            {p.qty <= 0 ? 'Out of Stock' : 'Add to Cart'}
          </button>
        </div>
      </div>
    </div>
  );
}
