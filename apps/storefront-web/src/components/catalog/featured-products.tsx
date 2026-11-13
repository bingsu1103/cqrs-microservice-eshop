"use client";

import { useQuery } from "@tanstack/react-query";
import { catalogApi, catalogKeys } from "@/api/catalog/queries";
import { EmptyState, ErrorState, ProductGridSkeleton } from "@/components/ui/async-state";
import { ProductCard } from "@/components/catalog/product-card";

export function FeaturedProducts() {
  const params = { page: 0, size: 4, sort: "UPDATED_DESC" as const };
  const query = useQuery({ queryKey: catalogKeys.productList(params), queryFn: () => catalogApi.listProducts(params) });
  if (query.isPending) return <ProductGridSkeleton />;
  if (query.isError) return <ErrorState onRetry={() => void query.refetch()} />;
  if (query.data.items.length === 0) return <EmptyState title="Chưa có sản phẩm" description="Các sản phẩm mới sẽ sớm xuất hiện tại đây." />;
  return (
    <div className="product-grid">
      {query.data.items.map((product) => <ProductCard product={product} key={product.productId}/>) }
    </div>
  );
}
