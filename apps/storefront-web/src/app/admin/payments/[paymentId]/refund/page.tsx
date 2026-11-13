import { RefundScreen } from "@/features/admin/refund-screen";
export default async function Page({params}:{params:Promise<{paymentId:string}>}){const {paymentId}=await params;return <RefundScreen paymentId={paymentId}/>}
