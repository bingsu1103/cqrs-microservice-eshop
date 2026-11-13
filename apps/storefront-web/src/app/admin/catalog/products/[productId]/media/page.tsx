import { ProductMediaScreen } from "@/features/admin/product-media-screen";
export default async function ProductMediaPage({ params }: { params: Promise<{ productId: string }> }) { const { productId } = await params; return <ProductMediaScreen productId={productId}/>; }
