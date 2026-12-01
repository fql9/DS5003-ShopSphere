import { Link } from 'react-router-dom';

export default function Footer() {
  return (
    <footer className="footer-shop">
      <div className="container">
        <div className="row g-4">
          <div className="col-lg-4">
            <Link className="brand-logo text-white mb-3 d-inline-flex" to="/">
              <i className="bi bi-bag-check-fill text-coral"></i>&nbsp;ShopSphere
            </Link>
            <p className="small mb-3">ShopSphere is a DS5003 course demo store. Browse electronics, fashion and home products. Free shipping on orders of ₹2,000 or more; flat ₹99 shipping below that. Payments are simulated.</p>
          </div>
          <div className="col-lg-2 col-6">
            <h6>Shop</h6>
            <Link to="/products">All Products</Link>
            <Link to="/products?cat=Electronics">Electronics</Link>
            <Link to="/products?cat=Fashion">Fashion</Link>
            <Link to="/products?cat=Home">Home</Link>
          </div>
          <div className="col-lg-2 col-6">
            <h6>Account</h6>
            <Link to="/login">Login</Link>
            <Link to="/register">Register</Link>
            <Link to="/cart">My Cart</Link>
            <Link to="/orders">My Orders</Link>
          </div>
          <div className="col-lg-2 col-6">
            <h6>Admin</h6>
            <Link to="/admin/login">Admin Login</Link>
          </div>
        </div>
        <hr className="border-light opacity-10 mt-4" />
        <div className="d-flex flex-column flex-md-row justify-content-between align-items-center small pt-2 gap-2">
          <span>© 2026 ShopSphere — DS5003 course demo. Not a real store; no real payments or deliveries.</span>
        </div>
      </div>
    </footer>
  );
}
