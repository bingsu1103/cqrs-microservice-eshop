"use client";

import Link from "next/link";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { notificationApi, notificationKeys } from "@/api/notification/queries";
import { formatDateTime } from "@/lib/format";

export function NotificationDetailScreen({ deliveryId }: { deliveryId: string }) {
  const queryClient = useQueryClient();
  const detail = useQuery({ queryKey: notificationKeys.detail(deliveryId), queryFn: () => notificationApi.detail(deliveryId) });
  const retry = useMutation({ mutationFn: () => notificationApi.retry(deliveryId), onSuccess: async () => { await queryClient.invalidateQueries({ queryKey: notificationKeys.all }); } });
  if (detail.isPending) return <div className="skeleton admin-table-skeleton"/>;
  if (detail.isError) return <div className="admin-alert danger"><strong>Không thể tải notification delivery.</strong></div>;
  const item = detail.data;
  return <><header className="admin-page-heading"><div><p><Link href="/admin/notifications">Notifications</Link> / Detail</p><h1>{item.eventType}</h1><span><code>{item.deliveryId}</code></span></div><span className={`admin-status ${item.status === "SENT" ? "active" : "draft"}`}>{item.status}</span></header><div className="projection-grid"><section className="admin-form-card"><h2>Delivery metadata</h2><dl className="payment-result"><div><dt>Recipient</dt><dd>{item.recipientEmail}</dd></div><div><dt>Subject</dt><dd>{item.subject}</dd></div><div><dt>Template</dt><dd>{item.templateKey}@{item.templateVersion}</dd></div><div><dt>Attempts</dt><dd>{item.attempts}</dd></div><div><dt>Created</dt><dd>{formatDateTime(item.createdAt)}</dd></div><div><dt>Next attempt</dt><dd>{formatDateTime(item.nextAttemptAt)}</dd></div><div><dt>Sent</dt><dd>{item.sentAt ? formatDateTime(item.sentAt) : "—"}</dd></div><div><dt>Version</dt><dd>{item.version}</dd></div></dl></section><aside className="admin-form-card"><h2>Failure & recovery</h2>{item.lastError ? <div className="admin-alert danger"><div><strong>Lỗi gần nhất</strong><p>{item.lastError}</p></div></div> : <div className="admin-empty">Không có lỗi delivery.</div>}<div className="security-note"><strong>Payload redacted</strong><p>Admin API không trả text/html body để giảm nguy cơ lộ dữ liệu khách hàng.</p></div>{item.status === "DEAD" && <button className="button danger notification-retry" disabled={retry.isPending} onClick={() => window.confirm("Đưa delivery này về retry queue?") && retry.mutate()}>{retry.isPending ? "Đang xếp hàng…" : "Retry delivery"}</button>}{retry.isError && <p className="inline-error">{retry.error.message}</p>}</aside></div></>;
}
