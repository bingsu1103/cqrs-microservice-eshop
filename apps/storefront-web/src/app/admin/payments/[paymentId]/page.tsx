import { PaymentLookupScreen } from "@/features/admin/payment-lookup-screen";
export default async function Page({params}:{params:Promise<{paymentId:string}>}){const {paymentId}=await params;return <PaymentLookupScreen initialPaymentId={paymentId}/>}
