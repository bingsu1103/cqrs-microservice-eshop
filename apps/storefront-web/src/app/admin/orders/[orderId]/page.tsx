import { AdminOrderDetailScreen } from "@/features/admin/admin-order-detail-screen";
export default async function AdminOrderDetailPage({params}:{params:Promise<{orderId:string}>}) { const {orderId}=await params; return <AdminOrderDetailScreen orderId={orderId}/>; }
