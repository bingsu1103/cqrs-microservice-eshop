import { ProductFormScreen } from "@/features/admin/product-form-screen";
export default async function EditProductPage({ params }: { params: Promise<{ productId: string }> }) { const { productId } = await params; return <ProductFormScreen productId={productId}/>; }
