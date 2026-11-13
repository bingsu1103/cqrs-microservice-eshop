import { AdminIntegrationGap } from "@/features/admin/admin-integration-gap";
export default function AdminOrdersPage() { return <AdminIntegrationGap title="Order operations" description="Customer order list hiện bị scope theo JWT subject; chưa có admin list contract." endpoints={["GET /api/v1/admin/orders?status=&dateFrom=&dateTo=&page=", "GET /api/v1/admin/orders/{orderId}"]}/>; }
