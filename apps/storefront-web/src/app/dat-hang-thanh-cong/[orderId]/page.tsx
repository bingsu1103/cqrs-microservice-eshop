import { PaymentResultScreen } from "@/features/payment/payment-result-screen";
export const metadata = { title: "Đặt hàng thành công", robots: { index: false, follow: false } };
export default async function Page({params}:{params:Promise<{orderId:string}>}){const {orderId}=await params;return <PaymentResultScreen orderId={orderId} mode="success"/>}
