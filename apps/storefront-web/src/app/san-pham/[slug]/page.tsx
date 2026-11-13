import type { Metadata } from "next";
import { ProductDetailScreen } from "@/features/catalog/product-detail-screen";

export const metadata: Metadata = { title: "Chi tiết sản phẩm", description: "Thông tin, phiên bản, giá và tồn kho sản phẩm tại Technology Eshop." };

export default async function ProductPage({params}:{params:Promise<{slug:string}>}){const {slug}=await params;return <ProductDetailScreen slug={slug}/>}
