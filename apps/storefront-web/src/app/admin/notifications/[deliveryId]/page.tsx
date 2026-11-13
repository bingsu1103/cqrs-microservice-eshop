import { NotificationDetailScreen } from "@/features/admin/notification-detail-screen";
export default async function Page({params}:{params:Promise<{deliveryId:string}>}){const {deliveryId}=await params;return <NotificationDetailScreen deliveryId={deliveryId}/>}
