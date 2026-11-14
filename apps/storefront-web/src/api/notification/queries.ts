import { apiRequest } from "@/api/core/client";
import { notificationDeliverySchema, notificationPageSchema, notificationStatsSchema } from "@/api/notification/schemas";

export const notificationKeys = {
  all: ["notifications"] as const,
  list: (params: Record<string, string | number | undefined>) => [...notificationKeys.all, "list", params] as const,
  detail: (id: string) => [...notificationKeys.all, "detail", id] as const,
  stats: () => [...notificationKeys.all, "stats"] as const,
};

export const notificationApi = {
  list: (params: { status?: string; q?: string; page?: number; size?: number }) => apiRequest({ path: "/api/v1/admin/notifications", search: params, schema: notificationPageSchema }),
  detail: (id: string) => apiRequest({ path: `/api/v1/admin/notifications/${encodeURIComponent(id)}`, schema: notificationDeliverySchema }),
  stats: () => apiRequest({ path: "/api/v1/admin/notifications/stats", schema: notificationStatsSchema }),
  retry: (id: string) => apiRequest({ path: `/api/v1/admin/notifications/${encodeURIComponent(id)}/retry`, method: "POST", schema: notificationDeliverySchema }),
};
