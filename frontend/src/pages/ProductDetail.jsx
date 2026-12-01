import { useEffect, useState } from 'react';
import { useParams, Link, useNavigate, useLocation } from 'react-router-dom';
import { products as productsApi, cart, getApiError } from '../services/api';
import { normalizeProduct, initReveal, showToast, money, FLAT_SHIPPING, FREE_SHIPPING_THRESHOLD } from '../utils/helpers';
import { useAuth } from '../context/AuthContext';
import { useCommerce } from '../context/CommerceContext';
import ProductCard from '../components/ProductCard';

export default function ProductDetail() {
  const { id } = useParams();
  const [product, setProduct]     = useState(null);
  const [related, setRelated]     = useState([]);
  const [qty, setQty]             = useState(1);
  const [loading, setLoading]     = useState(true);
  const { user } = useAuth();
  const { isWishlisted, toggleWishlist: toggle, refreshCart } = useCommerce();
  const nav = useNavigate();
  const loc = useLocation();
  const wishlisted = product ? isWishlisted(product.id) : false;

  useEffect(() => {
    setLoading(true);
    productsApi.getById(id).then(r => {
      const p = normalizeProduct(r.data);
      setProduct(p);
      productsApi.getAll().then(all => {
        const rel = (all.data || [])
          .map(normalizeProduct)
          .filter(x => x.category === p.category && x.id !== p.id)
          .slice(0, 4);
        setRelated(rel);
        setTimeout(() => initReveal(), 100);
      }).catch(() => {});
    }).catch(() => setProduct(null))
      .finally(() => setLoading(false));
  }, [id]);

  const changeQty = (d) => setQty(q => Math.max(1, Math.min(product?.qty || 1, q + d)));

  const requireLogin = () => {
    if (user) return true;
    showToast('Please log in to continue', true);
    nav('/login', { state: { from: loc.pathname + loc.search } });
    return false;
  };

  const addToCart = async () => {
    if (!requireLogin()) return false;
    try { await cart.add(product.id, qty); showToast('Added to cart!'); refreshCart(); return true; }
    catch (err) { showToast(getApiError(err, 'Failed to add to cart').message, true); return false; }
  };

  const buyNow = async () => {
    if (await addToCart()) nav('/checkout');
  };

  const toggleWishlist = () => {
    showToast(toggle(product) ? 'Added to wishlist!' : 'Removed from wishlist');
  };

  if (loading) return (
    <div className="container py-4">
      <div className="row g-4">
        <div className="col-lg-6"><div className="skeleton" style={{ height: 420, borderRadius: 18 }}></div></div>
        <div className="col-lg-6">
          <div className="skeleton mb-3" style={{ height: 32, width: '70%' }}></div>
          <div className="skeleton mb-3" style={{ height: 20, width: '40%' }}></div>
          <div className="skeleton mb-4" style={{ height: 60 }}></div>
          <div className="skeleton" style={{ height: 48, width: 200 }}></div>
        </div>
      </div>
    </div>
  );

  if (!product) return (
    <div className="container py-5 text-center">
      <h5>Product not found</h5>
      <Link to="/products" className="btn btn-primary mt-2">Back to Shop</Link>
    </div>
  );

  const off = product.mrp ? Math.round((1 - product.price / product.mrp) * 100) : 0;

  return (
    <div className="container py-4">
      <nav className="breadcrumb-shop">
        <Link to="/">Home</Link> / <Link to="/products">Shop</Link> / <span className="text-dark fw-semibold">{product.name}</span>
      </nav>

      <div className="row g-5">
        <div className="col-lg-6">
          <div className="pd-gallery-main mb-3">
            <img src={product.img} alt={product.name} />
          </div>
        </div>

        <div className="col-lg-6">
          <div className="product-cat">{product.category}</div>
          <h2 className="mb-2">{product.name}</h2>

          <div className="d-flex align-items-center gap-3 mb-3">
            <span className="price-now fs-2">₹{product.price.toLocaleString('en-IN')}</span>
            {product.mrp && (
              <>
                <span className="price-mrp fs-5">₹{product.mrp.toLocaleString('en-IN')}</span>
                <span className="price-off">{off}% off</span>
              </>
            )}
          </div>

          <p className="text-muted mb-4" style={{ lineHeight: 1.7 }}>{product.description}</p>

          <div className="mb-3">
            <span className={`badge rounded-pill px-3 py-2 ${product.qty <= 0 ? 'text-bg-danger' : product.qty < 15 ? 'text-bg-warning' : 'text-bg-success'}`}>
              <i className="bi bi-box-seam me-1"></i>
              {product.qty <= 0 ? 'Out of Stock' : product.qty < 15 ? `Only ${product.qty} left!` : `${product.qty} units available`}
            </span>
          </div>

          {/* Qty selector */}
          <div className="d-flex align-items-center gap-3 mb-4">
            <span className="fw-semibold">Quantity:</span>
            <div className="qty-selector">
              <button type="button" aria-label="Decrease quantity" onClick={() => changeQty(-1)}>−</button>
              <input type="text" value={qty} readOnly aria-label="Quantity" />
              <button type="button" aria-label="Increase quantity" onClick={() => changeQty(1)}>+</button>
            </div>
          </div>

          {/* Action buttons */}
          <div className="d-flex gap-3 flex-wrap mb-3">
            <button type="button" className="btn btn-outline-violet btn-lg flex-grow-1"
              disabled={product.qty <= 0} onClick={addToCart}>
              <i className="bi bi-cart-plus me-1"></i> Add to Cart
            </button>
            <button type="button" className="btn btn-coral btn-lg flex-grow-1"
              disabled={product.qty <= 0} onClick={buyNow}>
              <i className="bi bi-lightning-charge-fill me-1"></i> Buy Now
            </button>
          </div>

          {/* Wishlist button */}
          <button
            type="button"
            aria-pressed={wishlisted}
            className={`btn w-100 mb-4${wishlisted ? ' btn-danger' : ' btn-light-soft'}`}
            onClick={toggleWishlist}>
            <i className={`bi bi-heart${wishlisted ? '-fill' : ''} me-1`}></i>
            {wishlisted ? 'Remove from Wishlist' : 'Add to Wishlist'}
          </button>

          {/* Trust badges */}
          <div className="row g-3 small text-muted text-center">
            <div className="col-6"><i className="bi bi-truck fs-5 text-violet d-block mb-1" aria-hidden="true"></i>Free shipping on orders of {money(FREE_SHIPPING_THRESHOLD)}+ (flat {money(FLAT_SHIPPING)} below)</div>
            <div className="col-6"><i className="bi bi-info-circle fs-5 text-violet d-block mb-1" aria-hidden="true"></i>Demo store: payments are simulated</div>
          </div>
        </div>
      </div>

      {related.length > 0 && (
        <div className="mt-5">
          <h4 className="mb-4">You May Also Like</h4>
          <div className="row g-4">{related.map(p => <ProductCard key={p.id} p={p} />)}</div>
        </div>
      )}
    </div>
  );
}
