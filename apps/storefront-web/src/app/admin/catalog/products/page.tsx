import { Suspense } from "react";
import { AdminProductsScreen } from "@/features/admin/admin-products-screen";
export default function AdminProductsPage() { return <Suspense fallback={<div className="skeleton admin-table-skeleton"/>}><AdminProductsScreen/></Suspense>; }
