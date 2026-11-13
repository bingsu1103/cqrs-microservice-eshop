import { AdminShell } from "@/components/admin/admin-shell";

export const metadata = { title: { default: "Back-office", template: "%s | Technology Eshop Admin" }, robots: { index: false, follow: false } };

export default function AdminLayout({ children }: { children: React.ReactNode }) { return <AdminShell>{children}</AdminShell>; }
