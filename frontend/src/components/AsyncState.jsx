/**
 * Renders loading / error (with retry) / empty states, otherwise its children.
 *   <AsyncState loading={..} error={..} onRetry={load} empty={items.length === 0} emptyContent={...}>
 */
export default function AsyncState({
  loading, error, onRetry, empty, emptyContent, loadingText = 'Loading...', children,
}) {
  if (loading) {
    return (
      <div className="text-center py-5" role="status" aria-live="polite">
        <div className="loader-ring mx-auto"></div>
        <p className="text-muted small mt-3 mb-0">{loadingText}</p>
      </div>
    );
  }
  if (error) {
    return (
      <div className="admin-card d-flex align-items-start gap-3" role="alert" style={{ borderColor: '#f3d2d2' }}>
        <div className="stat-icon flex-shrink-0" style={{ background: 'var(--coral-dark)', width: 48, height: 48 }}>
          <i className="bi bi-exclamation-triangle-fill"></i>
        </div>
        <div>
          <h6 className="fw-bold mb-1">Something went wrong</h6>
          <p className="section-sub mb-2">{error}</p>
          {onRetry && (
            <button type="button" className="btn btn-primary btn-sm" onClick={onRetry}>
              <i className="bi bi-arrow-clockwise me-1"></i> Retry
            </button>
          )}
        </div>
      </div>
    );
  }
  if (empty && emptyContent) return emptyContent;
  return children;
}
