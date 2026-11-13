import { OrderDetailScreen } from "@/features/order/order-detail-screen";
export default async function OrderPage({params}:{params:Promise<{orderId:string}>}){const {orderId}=await params;return <OrderDetailScreen orderId={orderId}/>}
