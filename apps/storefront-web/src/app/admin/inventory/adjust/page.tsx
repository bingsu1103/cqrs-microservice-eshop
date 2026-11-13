import { Suspense } from "react";
import { StockAdjustmentScreen } from "@/features/admin/stock-adjustment-screen";
export default function AdjustPage() { return <Suspense fallback={<div className="skeleton admin-table-skeleton"/>}><StockAdjustmentScreen/></Suspense>; }
