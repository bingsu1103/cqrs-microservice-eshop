import { OrderProcessingScreen } from "@/features/order/order-processing-screen";
export default async function ProcessingPage({params}:{params:Promise<{orderId:string}>}){const {orderId}=await params;return <OrderProcessingScreen orderId={orderId}/>}
