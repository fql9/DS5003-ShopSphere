import { useEffect, useState, useRef } from 'react';
import { Link } from 'react-router-dom';
import { products as productsApi } from '../services/api';
import { normalizeProduct, deriveCategories, initReveal } from '../utils/helpers';
import ProductCard from '../components/ProductCard';

const SLIDES = [
  { eyebrow: "ShopSphere — DS5003 Course Demo",
    title: "Shop the <span class='gradient-word'>Future</span>,<br/>one cart at a time.",
    sub: "Electronics, fashion and home products in a demo store built for the DS5003 course." },
  { eyebrow: "Free Shipping from ₹2,000",
    title: "Simple pricing.<br/><span class='gradient-word'>Clear</span> totals.",
    sub: "Free shipping on orders of ₹2,000 or more, flat ₹99 below that. Tax and totals are shown before you order." },
  { eyebrow: "Home & Living Collection",
    title: "Smarter homes<br/>start <span class='gradient-word'>here</span>.",
    sub: "Browse home essentials alongside electronics and fashion." },
];

const CAT_ICONS = { Electronics:'bi-cpu-fill', Fashion:'bi-bag-heart-fill', Home:'bi-house-heart-fill' };

export default function Home() {
  const [slideIdx, setSlideIdx]   = useState(0);
  const [allProducts, setAll]     = useState([]);
  const [categories, setCategories] = useState([]);
  const timerRef = useRef(null);

  useEffect(() => {
    productsApi.getAll().then(r => {
      const prods = (r.data||[]).map(normalizeProduct);
      setAll(prods);
      setCategories(deriveCategories(prods));
    }).catch(()=>{});
  }, []);

  useEffect(() => { initReveal(); }, [allProducts]);

  useEffect(() => {
    timerRef.current = setInterval(() => setSlideIdx(i => (i+1) % SLIDES.length), 4500);
    return () => clearInterval(timerRef.current);
  }, []);

  const featured = allProducts.slice(0, 12);

  const bestsellers = allProducts.filter(p => p.qty > 0).slice(0, 4);
  const slide       = SLIDES[slideIdx];

  return (<>
    {/* ── Hero ── */}
    <header className="hero">
      <div className="hero-orb" style={{width:340,height:340,top:-100,right:-80,background:'rgba(99,102,241,.3)'}}></div>
      <div className="hero-orb" style={{width:220,height:220,bottom:-60,left:'10%',background:'rgba(236,72,153,.25)',animationDelay:'2s'}}></div>
      <div className="hero-orb" style={{width:160,height:160,top:'40%',left:'30%',background:'rgba(6,182,212,.2)',animationDelay:'4s'}}></div>
      <div className="container">
        <div className="row align-items-center gy-5">
          <div className="col-lg-6 hero-content">
            <div className="tag-pill mb-3">
              <i className="bi bi-stars"></i> {slide.eyebrow}
            </div>
            <h1 className="hero-title mb-0" dangerouslySetInnerHTML={{__html: slide.title}}></h1>
            <p className="hero-sub">{slide.sub}</p>
            <div className="d-flex gap-3 flex-wrap">
              <Link to="/products" className="btn btn-coral btn-lg">
                Shop Now <i className="bi bi-arrow-right ms-1"></i>
              </Link>
              <a href="#categories" className="btn btn-light-soft btn-lg" style={{background:'rgba(255,255,255,.12)',color:'#fff',border:'1.5px solid rgba(255,255,255,.25)'}}>
                Browse Categories
              </a>
            </div>
            <div className="hero-slide-dots">
              {SLIDES.map((_,i)=>(
                <button type="button" key={i} aria-label={`Show slide ${i+1}`} aria-current={slideIdx===i} className={slideIdx===i?'active':''} onClick={()=>setSlideIdx(i)} style={{border:0,padding:0}}></button>
              ))}
            </div>
          </div>
          <div className="col-lg-6 d-none d-lg-block">
            <div className="position-relative" style={{height:440}}>

              {/* Jacket image — top right — with Rating badge inside */}
              <div className="hero-card-float position-absolute" style={{width:260,top:0,right:40,borderRadius:18,overflow:'hidden',border:'3px solid rgba(255,255,255,.2)'}}>
                <img src="https://images.unsplash.com/photo-1591047139829-d91aecb6caea?w=500&q=80"
                  className="w-100 d-block" style={{height:260,objectFit:'cover'}} alt="" />
                <div className="glass-dark d-flex align-items-center gap-2 p-2"
                  style={{position:'absolute',bottom:10,left:10,right:10,borderRadius:12,zIndex:3}}>
                  <div style={{width:32,height:32,borderRadius:8,background:'var(--grad-primary)',display:'flex',alignItems:'center',justifyContent:'center',flexShrink:0}}>
                    <i className="bi bi-truck text-white" style={{fontSize:'.75rem'}} aria-hidden="true"></i>
                  </div>
                  <div style={{color:'#fff',lineHeight:1.3}}>
                    <div style={{fontSize:'.68rem',opacity:.75}}>Shipping</div>
                    <div style={{fontWeight:700,fontFamily:'Plus Jakarta Sans',fontSize:'.95rem'}}>Free over ₹2,000</div>
                  </div>
                </div>
              </div>

              {/* Headphones image — bottom left — with Orders badge inside */}
              <div className="hero-card-float position-absolute" style={{width:220,bottom:0,left:0,borderRadius:18,overflow:'hidden',border:'3px solid rgba(255,255,255,.2)',animationDelay:'1.5s'}}>
                <img src="https://images.unsplash.com/photo-1505740420928-5e560c06d30e?w=500&q=80"
                  className="w-100 d-block" style={{height:220,objectFit:'cover'}} alt="" />
                <div className="glass-dark d-flex align-items-center gap-2 p-2"
                  style={{position:'absolute',bottom:10,left:10,right:10,borderRadius:12,zIndex:3}}>
                  <div style={{width:32,height:32,borderRadius:8,background:'var(--grad-cyan)',display:'flex',alignItems:'center',justifyContent:'center',flexShrink:0}}>
                    <i className="bi bi-info-circle-fill text-white" style={{fontSize:'.75rem'}} aria-hidden="true"></i>
                  </div>
                  <div style={{color:'#fff',lineHeight:1.3}}>
                    <div style={{fontSize:'.68rem',opacity:.75}}>Payments</div>
                    <div style={{fontWeight:700,fontFamily:'Plus Jakarta Sans',fontSize:'.95rem'}}>Simulated (demo)</div>
                  </div>
                </div>
              </div>

            </div>
          </div>
        </div>
      </div>
    </header>

    {/* ── Stats strip ── */}
    <section style={{background:'var(--grad-primary)',padding:'1.5rem 0'}}>
      <div className="container">
        <div className="row g-3 text-white text-center">
          {[['₹0','Shipping on orders of ₹2,000+'],['₹99','Flat shipping below ₹2,000'],['5%','Tax, shown before you pay'],['Demo','DS5003 course project']].map(([n,l])=>(
            <div key={l} className="col-6 col-md-3">
              <div style={{fontFamily:'Plus Jakarta Sans',fontWeight:800,fontSize:'1.6rem'}}>{n}</div>
              <div style={{fontSize:'.85rem',opacity:.85}}>{l}</div>
            </div>
          ))}
        </div>
      </div>
    </section>

    {/* ── Categories ── */}
   {/* ── Categories ── */}
<section className="section" id="categories">

  <div className="container">

    {/* Section Header */}
    <div className="d-flex justify-content-between align-items-end mb-4 flex-wrap gap-3">

      <div>
        <span className="eyebrow">Browse</span>

        <h2 className="section-title mb-1">
          Shop by Category
        </h2>

        <p className="section-sub mb-0">
          Find exactly what you need across our most-loved collections.
        </p>
      </div>

      <div className="text-muted small">
        <i className="bi bi-arrow-left-right me-1"></i>
        Scroll to explore
      </div>

    </div>

    {/* Horizontal Categories */}
    {categories.length === 0 ? (

      <div className="text-center text-muted py-4">
        No categories yet.
      </div>

    ) : (

      <div
        className="category-scroll"
        style={{
          display: 'flex',
          gap: '1rem',
          overflowX: 'auto',
          overflowY: 'hidden',
          paddingBottom: '12px',
          scrollBehavior: 'smooth',
          WebkitOverflowScrolling: 'touch'
        }}
      >

        {categories.map(c => (

          <Link
            key={c.name}
            to={`/products?cat=${encodeURIComponent(c.name)}`}
            className="cat-card text-decoration-none"
            style={{
              minWidth: '220px',
              flex: '0 0 220px'
            }}
          >

            <div className="cat-icon">
              <i
                className={`bi ${
                  CAT_ICONS[c.name] || 'bi-grid'
                }`}
              ></i>
            </div>

            <h5
              className="mb-1"
              style={{
                fontFamily: 'Plus Jakarta Sans',
                fontWeight: 700
              }}
            >
              {c.name}
            </h5>

            <p className="text-muted small mb-2">
              {c.count} Products
            </p>

            <span className="tag-pill">
              <i className="bi bi-arrow-right me-1"></i>
              Explore
            </span>

          </Link>

        ))}

      </div>

    )}

  </div>

</section>

    {/* ── Featured ── */}
    <section className="section bg-lilac">
      <div className="container">
        <div className="d-flex justify-content-between align-items-end mb-4 flex-wrap gap-3">
          <div><span className="eyebrow">Handpicked</span><h2 className="section-title mb-0">Featured Products</h2></div>
          <Link to="/products" className="btn btn-outline-violet">View All <i className="bi bi-arrow-right"></i></Link>
        </div>
        <div className="row g-4">
          {featured.length===0 && <div className="col-12 text-center text-muted py-4">No products available yet.</div>}
          {featured.map(p=><ProductCard key={p.id} p={p}/>)}
        </div>
      </div>
    </section>

    {/* ── Bestsellers ── */}
    <section className="section">
      <div className="container">
        <div className="d-flex justify-content-between align-items-end mb-4 flex-wrap gap-3">
          <div><span className="eyebrow">Featured</span><h2 className="section-title mb-0">Featured Products</h2></div>
          <Link to="/products" className="btn btn-outline-violet">View All <i className="bi bi-arrow-right"></i></Link>
        </div>
        <div className="row g-4">
          {bestsellers.map(p=><ProductCard key={p.id} p={p}/>)}
        </div>
      </div>
    </section>

    {/* ── About this demo ── */}
    <section className="section bg-lilac" id="about">
      <div className="container text-center" style={{maxWidth:720}}>
        <span className="eyebrow justify-content-center w-100">About</span>
        <h2 className="section-title">A course demo, not a real store</h2>
        <p className="section-sub mx-auto mb-4">
          ShopSphere is a DS5003 course project. Orders, inventory and the admin dashboard run against a real backend,
          but payments are simulated and nothing is shipped.
        </p>
        <Link to="/products" className="btn btn-primary btn-lg">Browse Products <i className="bi bi-arrow-right ms-1"></i></Link>
      </div>
    </section>
  </>);
}
