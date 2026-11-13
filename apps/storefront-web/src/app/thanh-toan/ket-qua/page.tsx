import { PaymentResultScreen } from "@/features/payment/payment-result-screen";
export const metadata = { title: "Kết quả thanh toán", robots: { index: false, follow: false } };
export default async function Page({searchParams}:{searchParams:Promise<Record<string,string|string[]|undefined>>}){const params=await searchParams;const raw=params.orderId;const orderId=Array.isArray(raw)?raw[0]:raw;return <PaymentResultScreen orderId={orderId} mode="result"/>}
