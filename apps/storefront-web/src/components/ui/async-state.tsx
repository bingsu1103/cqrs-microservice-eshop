export function ProductGridSkeleton({ count = 4 }: { count?: number }) {
  return (
    <div className="product-grid" aria-label="Đang tải sản phẩm" aria-busy="true">
      {Array.from({ length: count }, (_, index) => (
        <div className="product-card skeleton-card" key={index}>
          <span className="skeleton skeleton-image" />
          <span className="skeleton skeleton-line short" />
          <span className="skeleton skeleton-line" />
          <span className="skeleton skeleton-line medium" />
        </div>
      ))}
    </div>
  );
}

export function EmptyState({ title, description }: { title: string; description: string }) {
  return <div className="async-state"><span aria-hidden="true">⌕</span><h3>{title}</h3><p>{description}</p></div>;
}

export function ErrorState({ onRetry }: { onRetry: () => void }) {
  return <div className="async-state error-state"><span aria-hidden="true">!</span><h3>Chưa thể tải sản phẩm</h3><p>Dịch vụ Catalog đang tạm thời không khả dụng.</p><button className="button secondary" onClick={onRetry} type="button">Thử lại</button></div>;
}
